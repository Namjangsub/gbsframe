package com.dksys.biz.user.am.am11.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.io.Reader;
import java.sql.Clob;
import java.lang.reflect.Method;
import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dksys.biz.user.am.am11.mapper.AM11Mapper;
import com.dksys.biz.user.am.am11.service.AM11Svc;
import com.dksys.biz.util.SenderNameResolver;
import com.dksys.biz.user.am.event.ApprovalEvent;
import com.dksys.biz.user.am.postprocessor.ApprovalPostProcessorRegistry;
import com.dksys.biz.user.am.queue.service.ApprovalQueueSvc;
import com.dksys.biz.user.wb.wb20.service.WB20Svc;
import com.dksys.biz.user.am.util.ApprovalSecurityUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
@Transactional(rollbackFor = Exception.class)
public class AM11SvcImpl implements AM11Svc {

    private final Logger logger = LoggerFactory.getLogger(AM11SvcImpl.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private AM11Mapper am11Mapper;

    @Autowired
    private ApprovalPostProcessorRegistry postProcessorRegistry;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private ApprovalQueueSvc approvalQueueSvc;

    @Autowired
    private WB20Svc wb20Svc;

    @Autowired(required = false)
    private com.dksys.biz.user.wb.wb20.service.SseNotificationService sseNotificationService;

    @Autowired
    private SenderNameResolver senderNameResolver;

    @Autowired(required = false)
    private com.dksys.biz.user.pm.pm07.service.PM07Svc pm07Svc;

    @Autowired(required = false)
    private com.dksys.biz.user.pm.pm08.service.PM08Svc pm08Svc;

    @Autowired(required = false)
    private com.dksys.biz.user.qm.qm01.mapper.QM01Mapper qm01Mapper;

    @Autowired(required = false)
    private com.dksys.biz.user.wb.wb24.mapper.WB24Mapper wb24Mapper;

    @Autowired(required = false)
    private com.dksys.biz.user.qm.qm01.service.impl.QualityAmSyncAdapter qualityAmSyncAdapter;

    @Autowired(required = false)
    private com.dksys.biz.user.wb.wb24.service.impl.WbsIssueAmSyncAdapter wbsIssueAmSyncAdapter;

    @Override
    public Map<String, Object> selectApprovalDocDetail(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();

        Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(paramMap);
        if (docInfo == null || docInfo.isEmpty()) {
            logger.warn("[AM 상세조회] 문서 조회 결과 없음: docId={}, authenticatedUserId={}", paramMap.get("docId"), paramMap.get("userId"));
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "해당 결재문서가 존재하지 않습니다.");
            return resultMap;
        }

        normalizeClobValues(docInfo);
        docInfo = new HashMap<>(docInfo);

        List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(paramMap);

        // 권한 검증 전에는 협조 개방/결재 상태 보정 등 문서 상태를 변경하지 않는다.
        String userId = (String) paramMap.get("userId");
        if (!isAuthorizedDocViewer(userId, docInfo, lineList)) {
            logger.warn("[AM 상세조회] 열람 권한 불일치: docId={}, authenticatedUserId={}", paramMap.get("docId"), userId);
            resultMap.put("resultCode", "403");
            resultMap.put("resultMessage", "해당 결재문서에 대한 열람 권한이 없습니다.");
            return resultMap;
        }

        // 모든 구속/후결 결재선이 완료된 문서가 진행중 상태로 남아있으면 COMPLETED로 즉시 자동 보정
        reconcileCompletedDocStatusIfNeeded(paramMap, docInfo);

        // 협조(COOP) 순번 도래 보정: 선행 구속(APPR/AGREE) 결재가 모두 끝난 READY 협조 라인만 PENDING으로 개방
        String currentDocStatus = (String) docInfo.get("docStatus");
        if ("REQUEST".equals(currentDocStatus) || "PROGRESS".equals(currentDocStatus)
                || "POST_PROGRESS".equals(currentDocStatus) || "COMPLETED".equals(currentDocStatus)) {
            if (lineList != null) {
                Map<String, Object> coopOpenParam = new HashMap<>(paramMap);
                if (coopOpenParam.get("pgmId") == null) {
                    coopOpenParam.put("pgmId", "AM11_DETAIL");
                }
                openEligibleCoopLines(lineList, coopOpenParam);
            }
        }

        if ("PM08".equals(String.valueOf(docInfo.get("erpBizType")))) {
            Map<String, Object> managerParam = new HashMap<>();
            managerParam.put("approverId", userId);
            managerParam.put("draUserId", docInfo.get("draUserId"));
            docInfo.put("pm08TeamManagerOpinionRequired", "Y".equals(am11Mapper.selectPm08TeamManagerYn(managerParam)) ? "Y" : "N");
        }

        // 1-1. 비-CR02 결재 커서 보정 (권한 검증 통과 후에만 실행, 보정 시 결재선 재조회)
        if (!"CR02".equals(String.valueOf(docInfo.get("erpBizType")))
                && !reconcileBindingCursor(paramMap, docInfo).isEmpty()) {
            lineList = am11Mapper.selectApprovalLineList(paramMap);
        }

        String erpBizTypeStr = String.valueOf(docInfo.get("erpBizType"));
        if ("WB24".equals(erpBizTypeStr) || "QM01".equals(erpBizTypeStr)) {
            Map<String, String> actMhRow = findActMhRequiredRow(docInfo, lineList, userId);
            docInfo.put("wb24ActMhInputRequired", actMhRow != null ? "Y" : "N");
            if (actMhRow != null) {
                // docInfo.put("wb24ActMhDefault", valueOf(actMhRow.get("actMh")));
                docInfo.put("wb24ActHrDefault", valueOf(actMhRow.get("actHr")));
                docInfo.put("wb24ActDayDefault", valueOf(actMhRow.get("actDay")));
            }
        }
        if ("WB24".equals(erpBizTypeStr) || "QM01".equals(erpBizTypeStr)) {
            enrichBizCoachingEditInfo(docInfo, lineList, userId);
        }

        // 2. 문서 열람(읽음) 이력 자동 기록 (권한이 검증된 경우만)
        if (userId != null && !userId.trim().isEmpty()) {
            try {
                recordDocumentRead(paramMap);
            } catch (Exception e) {
                logger.warn("문서 열람 이력 기록 예외: docId={}, userId={}", paramMap.get("docId"), userId, e);
            }
        }

        List<Map<String, Object>> histList = am11Mapper.selectApprovalHistList(paramMap);

        resultMap.put("docInfo", docInfo);
        resultMap.put("lineList", lineList);
        resultMap.put("histList", histList);
        writeAudit(paramMap, docInfo, "DOC_VIEW", "문서 상세 조회");
        resultMap.put("resultCode", "200");
        resultMap.put("resultMessage", "조회에 성공하였습니다.");
        return resultMap;
    }

    /** Tibero CLOB 객체를 jsonView가 직렬화할 수 있는 문자열로 변환한다. */
    private void normalizeClobValues(Map<String, Object> docInfo) {
        for (Map.Entry<String, Object> entry : docInfo.entrySet()) {
            Object value = entry.getValue();
            if (value == null || !value.getClass().getName().toLowerCase().contains("clob")) continue;
            try {
                Method method = value instanceof Clob
                        ? Clob.class.getMethod("getCharacterStream")
                        : value.getClass().getDeclaredMethod("getCharacterStream");
                method.setAccessible(true);
                StringBuilder text = new StringBuilder();
                char[] buffer = new char[4096];
                try (Reader reader = (Reader) method.invoke(value)) {
                    int read;
                    while ((read = reader.read(buffer)) != -1) text.append(buffer, 0, read);
                }
                entry.setValue(text.toString());
            } catch (Exception e) {
                throw new IllegalStateException("결재문서 CLOB 응답 변환 실패: " + entry.getKey(), e);
            }
        }
    }

    @Override
    public Map<String, Object> saveApprovalDraft(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        String userId = (String) paramMap.get("userId");
        String docId = (String) paramMap.get("docId");

        // 기안자 스냅샷 정보 보강
        enrichDrafterSnapshot(paramMap, userId);
        paramMap.put("docStatus", "DRAFT");

        if (docId == null || docId.trim().isEmpty()) {
            docId = am11Mapper.selectNextDocId();
            paramMap.put("docId", docId);
            String docNo = am11Mapper.selectNextDocNo(paramMap);
            paramMap.put("docNo", docNo);

            am11Mapper.insertApprovalDoc(paramMap);
        } else {
            // 기존 문서 상태 확인
            Map<String, Object> existDoc = am11Mapper.selectApprovalDocForUpdate(paramMap);
            if (existDoc == null) {
                resultMap.put("resultCode", "500");
                resultMap.put("resultMessage", "수정 대상 문서가 존재하지 않습니다.");
                return resultMap;
            }
            if (!"DRAFT".equals(existDoc.get("docStatus"))) {
                resultMap.put("resultCode", "500");
                resultMap.put("resultMessage", "임시저장 상태인 문서만 수정할 수 있습니다.");
                return resultMap;
            }
            am11Mapper.updateApprovalDoc(paramMap);
        }

        // 결재선 저장 (기존 라인 삭제 후 재등록)
        saveApprovalLines(docId, paramMap, "READY");

        resultMap.put("docId", docId);
        resultMap.put("docNo", paramMap.get("docNo"));
        resultMap.put("resultCode", "200");
        resultMap.put("resultMessage", "임시저장되었습니다.");
        return resultMap;
    }

    @Override
    public Map<String, Object> submitApproval(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        String userId = (String) paramMap.get("userId");
        String docId = (String) paramMap.get("docId");

        // 기안자 스냅샷 정보 보강
        enrichDrafterSnapshot(paramMap, userId);

        boolean isNew = (docId == null || docId.trim().isEmpty());
        if (isNew) {
            docId = am11Mapper.selectNextDocId();
            paramMap.put("docId", docId);
            String docNo = am11Mapper.selectNextDocNo(paramMap);
            paramMap.put("docNo", docNo);
        } else {
            Map<String, Object> existDoc = am11Mapper.selectApprovalDocForUpdate(paramMap);
            if (existDoc == null) {
                resultMap.put("resultCode", "500");
                resultMap.put("resultMessage", "상신 대상 문서가 존재하지 않습니다.");
                return resultMap;
            }
            String currStatus = (String) existDoc.get("docStatus");
            if (!"DRAFT".equals(currStatus) && !"REJECTED".equals(currStatus)) {
                resultMap.put("resultCode", "500");
                resultMap.put("resultMessage", "임시저장 또는 반려 상태의 문서만 상신할 수 있습니다.");
                return resultMap;
            }
        }

        // 결재선 파싱 및 검증
        List<Map<String, Object>> lineList = parseLineList(paramMap.get("lineList"));
        if (lineList == null || lineList.isEmpty()) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "지정된 결재선이 없습니다. 최소 1명 이상의 결재자를 지정하십시오.");
            return resultMap;
        }
        // ERP/WB20 기존 결재선 명칭을 AM 표준 명칭으로 정규화한다.
        for (Map<String, Object> line : lineList) {
            if (line == null) continue;
            if (line.get("approverId") == null) line.put("approverId", line.get("todoId"));
            if (line.get("lineSeq") == null) line.put("lineSeq", line.get("sanctnSn"));
            if (line.get("lineType") == null) {
                Object gb = line.get("gb");
                line.put("lineType", "공유".equals(String.valueOf(gb)) || "REF".equals(String.valueOf(gb)) ? "REF" : "APPR");
            }
        }
        // 이후 saveApprovalLines()가 동일한 정규화 결과를 사용하도록 원본 파라미터에도 반영한다.
        paramMap.put("lineList", lineList);
        for (Map<String, Object> line : lineList) {
            if (line == null || line.get("approverId") == null
                    || String.valueOf(line.get("approverId")).trim().isEmpty()
                    || line.get("lineSeq") == null || line.get("lineType") == null
                    || String.valueOf(line.get("lineType")).trim().isEmpty()) {
                throw new IllegalArgumentException("AM 결재선 필수 매핑값(approverId, lineSeq, lineType)이 누락되었습니다.");
            }
        }
        String erpBizType = String.valueOf(paramMap.get("erpBizType"));
        boolean wb20Linked = "WB20".equals(erpBizType) || "PM07".equals(erpBizType)
                || "PM08".equals(erpBizType) || "PM51".equals(erpBizType)
                || "PM52".equals(erpBizType) || "CR02".equals(erpBizType)
                || "WB24".equals(erpBizType) || "QM01".equals(erpBizType);
        if (wb20Linked) {
            for (Map<String, Object> line : lineList) {
                if (line.get("wb20TodoNo") == null || String.valueOf(line.get("wb20TodoNo")).trim().isEmpty()
                        || line.get("wb20Div2CodeId") == null || String.valueOf(line.get("wb20Div2CodeId")).trim().isEmpty()) {
                    throw new IllegalArgumentException("WB20 연계 필수 매핑값(wb20TodoNo, wb20Div2CodeId)이 누락되어 결재선을 저장할 수 없습니다.");
                }
            }
        }

        // 1차 결재자 정보 추출
        int autoApprovedCount = 0;
        Object autoCountValue = paramMap.get("autoApprovedCount");
        if (autoCountValue != null) {
            autoApprovedCount = Math.max(0, Math.min(Integer.parseInt(String.valueOf(autoCountValue)), lineList.size()));
        }
        int cursorIdx = firstBindingIndex(lineList, autoApprovedCount);
        boolean postOnlyStart = false;
        if (cursorIdx >= lineList.size()) {
            int postIdx = firstPostIndex(lineList, autoApprovedCount);
            if (postIdx < lineList.size()) {
                cursorIdx = postIdx;
                postOnlyStart = true;
            }
        }
        boolean completedBySource = cursorIdx >= lineList.size();
        Map<String, Object> firstApprover = completedBySource ? lineList.get(lineList.size() - 1) : lineList.get(cursorIdx);
        String initialDocStatus = completedBySource ? "COMPLETED" : (postOnlyStart ? "POST_PROGRESS" : "REQUEST");
        paramMap.put("currLineSeq", completedBySource ? lineList.size() : cursorIdx + 1);
        paramMap.put("currApproverId", completedBySource ? null : firstApprover.get("approverId"));
        paramMap.put("currApproverNm", completedBySource ? null : firstApprover.get("approverNm"));
        paramMap.put("docStatus", initialDocStatus);
        if (!completedBySource && firstApprover.get("wb20Div2CodeId") != null) {
            paramMap.put("todoDiv2CodeId", firstApprover.get("wb20Div2CodeId"));
        }

        if (isNew) {
            am11Mapper.insertApprovalDoc(paramMap);
        } else {
            am11Mapper.updateApprovalDoc(paramMap);
        }

        // 결재선 스냅샷 저장 (1차 결재자는 PENDING, 나머지는 READY)
        saveApprovalLines(docId, paramMap, completedBySource ? "APPROVED" : "PENDING");

        // 행위 이력 기록
        paramMap.put("actType", "SUBMIT");
        paramMap.put("prevStatus", isNew ? "NEW" : "DRAFT");
        paramMap.put("nextStatus", initialDocStatus);
        paramMap.put("actOpinion", "결재 상신");
        am11Mapper.insertApprovalHist(paramMap);
        writeAudit(paramMap, paramMap, "SUBMIT", "결재 상신");

        // 1차 결재자 알림은 ApprovalNotificationEventListener(SUBMIT, 템플릿 10009)가 발송하므로 평문 중복 적재 제외

        // 상신 시 열린 추가 결재자(병렬 AGREE) 및 순번 도래 협조(COOP) 대상자에게 알림을 보낸다.
        List<String> initialBindingReceiverIds = new ArrayList<>();
        if (paramMap.get("currApproverId") != null && !String.valueOf(paramMap.get("currApproverId")).trim().isEmpty()) {
            initialBindingReceiverIds.add(String.valueOf(paramMap.get("currApproverId")).trim());
        }
        List<String> initialCoopReceiverIds = new ArrayList<>();
        try {
            Map<String, Object> savedQuery = new HashMap<>(paramMap);
            savedQuery.put("docId", docId);
            List<Map<String, Object>> savedLines = am11Mapper.selectApprovalLineList(savedQuery);
            if (savedLines != null) {
                Object firstReceiverId = paramMap.get("currApproverId"); // 위에서 이미 SUBMIT 이벤트로 발송한 1차 수신자
                for (Map<String, Object> savedLine : savedLines) {
                    if (!"PENDING".equals(savedLine.get("lineStatus"))) {
                        continue;
                    }
                    String savedType = lineTypeOf(savedLine);
                    String savedApproverId = savedLine.get("approverId") == null ? "" : String.valueOf(savedLine.get("approverId")).trim();
                    if (savedApproverId.isEmpty()) {
                        continue;
                    }
                    if ("COOP".equals(savedType)) {
                        initialCoopReceiverIds.add(savedApproverId);
                    } else if (("APPR".equals(savedType) || "AGREE".equals(savedType)) && !initialBindingReceiverIds.contains(savedApproverId)) {
                        initialBindingReceiverIds.add(savedApproverId);
                    }

                    // 1차 수신자(currApproverId)와 동일인이면 SUBMIT 이벤트와 중복 발송 방지
                    if (firstReceiverId != null && String.valueOf(firstReceiverId).equals(savedApproverId)) {
                        continue;
                    }

                    if ("COOP".equals(savedType)) {
                        if ("PM07".equals(paramMap.get("erpBizType"))) {
                            Map<String, Object> coopExtra = new HashMap<>(paramMap);
                            if (savedLine.get("wb20TodoNo") != null) coopExtra.put("wb20TodoNo", savedLine.get("wb20TodoNo"));
                            if (savedLine.get("wb20Div2CodeId") != null) coopExtra.put("todoDiv2CodeId", savedLine.get("wb20Div2CodeId"));
                            eventPublisher.publishEvent(new ApprovalEvent(
                                "COOP_REQUEST", docId, (String) paramMap.get("docNo"), (String) paramMap.get("docTitle"),
                                (String) paramMap.get("draUserId"), (String) paramMap.get("draUserNm"),
                                savedApproverId, (String) savedLine.get("approverNm"),
                                coopExtra
                            ));
                            continue;
                        }
                        Map<String, Object> coopNotif = new HashMap<>();
                        coopNotif.put("docId", docId);
                        coopNotif.put("eventType", "SUBMIT");
                        coopNotif.put("receiverId", savedApproverId);
                        coopNotif.put("receiverNm", savedLine.get("approverNm"));
                        coopNotif.put("notifChannel", "KAKAO");
                        coopNotif.put("notifTitle", "[" + paramMap.get("docNo") + "] 협조 요청 문서가 도착했습니다");
                        coopNotif.put("notifMsg", paramMap.get("draUserNm") + "님이 협조(의견)를 요청하였습니다: " + paramMap.get("docTitle"));
                        Map<String, Object> lineSource = new HashMap<>(paramMap);
                        if (savedLine.get("wb20TodoNo") != null) lineSource.put("wb20TodoNo", savedLine.get("wb20TodoNo"));
                        if (savedLine.get("wb20Div2CodeId") != null) lineSource.put("todoDiv2CodeId", savedLine.get("wb20Div2CodeId"));
                        enqueueApprovalNotification(coopNotif, lineSource);
                    } else if (!completedBySource && ("APPR".equals(savedType) || "AGREE".equals(savedType))) {
                        Map<String, Object> agreeNotif = new HashMap<>();
                        agreeNotif.put("docId", docId);
                        agreeNotif.put("eventType", "SUBMIT");
                        agreeNotif.put("receiverId", savedApproverId);
                        agreeNotif.put("receiverNm", savedLine.get("approverNm"));
                        agreeNotif.put("notifChannel", "KAKAO");
                        agreeNotif.put("notifTitle", "[" + paramMap.get("docNo") + "] 결재 대기 문서가 도착했습니다");
                        agreeNotif.put("notifMsg", paramMap.get("draUserNm") + "님이 결재를 상신하였습니다: " + paramMap.get("docTitle"));
                        Map<String, Object> lineSource = new HashMap<>(paramMap);
                        if (savedLine.get("wb20TodoNo") != null) lineSource.put("wb20TodoNo", savedLine.get("wb20TodoNo"));
                        if (savedLine.get("wb20Div2CodeId") != null) lineSource.put("todoDiv2CodeId", savedLine.get("wb20Div2CodeId"));
                        enqueueApprovalNotification(agreeNotif, lineSource);
                    }
                }
            }
        } catch (Exception ne) {
            logger.warn("상신 병렬/협조 알림 등록 경고: docId={}", docId, ne);
        }

        // 비동기 알림 이벤트 발행 (Commit 후 실행)
        eventPublisher.publishEvent(new ApprovalEvent(
            "SUBMIT", docId, (String) paramMap.get("docNo"), (String) paramMap.get("docTitle"),
            (String) paramMap.get("draUserId"), (String) paramMap.get("draUserNm"),
            (String) paramMap.get("currApproverId"), (String) paramMap.get("currApproverNm"),
            paramMap
        ));

        // SSE 알림 및 카운트 갱신 트리거 (상신 완료 시 1차 병렬 결재자 전원에게 툴팁 전송)
        if (sseNotificationService != null) {
            try {
                String coCd = String.valueOf(paramMap.get("coCd") != null ? paramMap.get("coCd") : "GUN");
                String draUserId = (String) paramMap.get("draUserId");

                if (!initialBindingReceiverIds.isEmpty()) {
                    Map<String, Object> notiInfo = new HashMap<>();
                    notiInfo.put("senderNm", senderNameResolver.resolveSenderNm((String) paramMap.get("draUserNm"), null, draUserId));
                    notiInfo.put("senderId", draUserId);
                    notiInfo.put("todoTitl", paramMap.get("docTitle"));
                    notiInfo.put("todoDiv2Nm", paramMap.get("docNm") != null ? paramMap.get("docNm") : "전자결재");
                    notiInfo.put("todoDiv2CodeId", paramMap.get("todoDiv2CodeId"));
                    notiInfo.put("todoNo", paramMap.get("erpBizKey"));
                    notiInfo.put("actionType", "NEW_APPROVAL");

                    List<String> relatedIds = new ArrayList<>(initialBindingReceiverIds);
                    relatedIds.add(draUserId);
                    relatedIds.addAll(initialCoopReceiverIds);
                    sseNotificationService.triggerSequentialApprovalNoti(
                        coCd,
                        initialBindingReceiverIds,
                        notiInfo,
                        relatedIds.toArray(new String[0])
                    );
                } else if (!initialCoopReceiverIds.isEmpty()) {
                    List<String> relatedIds = new ArrayList<>(initialCoopReceiverIds);
                    relatedIds.add(draUserId);
                    sseNotificationService.triggerCountUpdate(coCd, relatedIds.toArray(new String[0]));
                } else {
                    sseNotificationService.triggerCountUpdate(coCd, draUserId);
                }
            } catch (Exception sseEx) {
                logger.warn("AM 상신 후 SSE 알림 트리거 실패: docId={}", docId, sseEx);
            }
        }

        resultMap.put("docId", docId);
        resultMap.put("docNo", paramMap.get("docNo"));
        resultMap.put("resultCode", "200");
        resultMap.put("resultMessage", "결재가 성공적으로 상신되었습니다.");
        return resultMap;
    }

    @Override
    public Map<String, Object> approveDocument(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        String docId = (String) paramMap.get("docId");
        String userId = (String) paramMap.get("userId");
        String userNm = (String) paramMap.get("userNm");
        String apprOpinion = (String) paramMap.get("apprOpinion");
        Object pgmIdObj = paramMap.get("pgmId");
        if (pgmIdObj == null || String.valueOf(pgmIdObj).trim().isEmpty()) {
            paramMap.put("pgmId", "AM11_APPR");
        }

        // 1. 동시성 비관적 Lock (FOR UPDATE NOWAIT)
        Map<String, Object> docLock;
        try {
            docLock = am11Mapper.selectApprovalDocForUpdate(paramMap);
        } catch (Exception e) {
            logger.warn("동시성 충돌 감지 (Lock 실패): docId={}", docId, e);
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 다른 사용자에 의해 결재 처리 중인 문서입니다. 잠시 후 다시 확인하십시오.");
            return resultMap;
        }

        if (docLock == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "결재 대상 문서를 찾을 수 없습니다.");
            return resultMap;
        }

        docLock = new HashMap<>(docLock);
        if (("PM07".equals(docLock.get("erpBizType")) || "PM51".equals(docLock.get("erpBizType")) || "PM52".equals(docLock.get("erpBizType")) || "PM08".equals(docLock.get("erpBizType")) || "CR02".equals(docLock.get("erpBizType")) || "WB24".equals(docLock.get("erpBizType")) || "QM01".equals(docLock.get("erpBizType")))
                && am11Mapper.selectLinkedSourceCount(docLock) == 0) {
            resultMap.put("resultCode", "409");
            resultMap.put("resultMessage", "원본 ERP 결재문서가 삭제되어 승인할 수 없습니다.");
            return resultMap;
        }

        reconcileCompletedDocStatusIfNeeded(paramMap, docLock);
        String docStatus = (String) docLock.get("docStatus");
        boolean completedDoc = "COMPLETED".equals(docStatus);
        if (!"REQUEST".equals(docStatus) && !"PROGRESS".equals(docStatus) && !"POST_PROGRESS".equals(docStatus) && !completedDoc) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "진행 중인 결재 문서가 아닙니다. (현재 상태: " + docStatus + ")");
            return resultMap;
        }

        if (!completedDoc) {
            if ("CR02".equals(String.valueOf(docLock.get("erpBizType")))) {
                reconcileCr02CurrentApprovalStage(paramMap, docLock, userId);
            } else {
                reconcileBindingCursor(paramMap, docLock);
            }
        }

        if (!isCurrentApprovalActor(paramMap, docLock)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 결재자 또는 대결자만 승인할 수 있습니다.");
            return resultMap;
        }

        // docInfo 호이스트 (알림 이벤트에 실제 docTitle/docDataJson 등 필요)
        Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(paramMap);
        if (docInfo != null) {
            paramMap.put("docTitle", docInfo.get("docTitle"));
            paramMap.put("docDataJson", docInfo.get("docDataJson"));
        }
        // PM07/PM08 리치 발송용 필드 추가
        paramMap.put("erpBizType", docLock.get("erpBizType"));
        paramMap.put("erpBizKey", docLock.get("erpBizKey"));
        paramMap.put("coCd", docLock.get("coCd"));

        // 2. 현재 결재선 목록 확인
        // CamelMap.put은 camelCase 키를 변형하므로 상태를 수정할 목록은 일반 Map으로 복사한다.
        docLock = new HashMap<>(docLock);
        List<Map<String, Object>> lineList = new ArrayList<>();
        for (Map<String, Object> line : am11Mapper.selectApprovalLineList(paramMap)) {
            lineList.add(new HashMap<>(line));
        }
        int currLineSeq = Integer.parseInt(String.valueOf(docLock.get("currLineSeq")));

        // 현재자 판정: userId(또는 대결)이 소유한 PENDING 라인 찾기 (병렬 AGREE 지원)
        // 1차: 직접 소유 (userId == approverId)
        Map<String, Object> actingLine = null;
        boolean isDelegate = false;
        for (Map<String, Object> line : lineList) {
            String status = (String) line.get("lineStatus");
            if ("PENDING".equals(status)) {
                String approverId = (String) line.get("approverId");
                if (userId.equals(approverId)) {
                    actingLine = line;
                    break;  // 최저 seq부터 차순 우선
                }
            }
        }

        // 2차: 대결(위임) 소유
        if (actingLine == null) {
            for (Map<String, Object> line : lineList) {
                String status = (String) line.get("lineStatus");
                if ("PENDING".equals(status)) {
                    String approverId = (String) line.get("approverId");
                    Map<String, Object> delegParam = new HashMap<>();
                    delegParam.put("originUserId", approverId);
                    delegParam.put("delegateUserId", userId);
                    Map<String, Object> activeDeleg = am11Mapper.selectActiveDelegation(delegParam);
                    if (activeDeleg != null) {
                        actingLine = line;
                        isDelegate = true;
                        break;
                    }
                }
            }
        }

        if (actingLine == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 결재 순번의 정보를 찾을 수 없습니다.");
            return resultMap;
        }

        int actingSeq = Integer.parseInt(String.valueOf(actingLine.get("lineSeq")));
        String actingType = lineTypeOf(actingLine);
        if (completedDoc && !"COOP".equals(actingType)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "진행 중인 결재 문서가 아닙니다. (현재 상태: " + docStatus + ")");
            return resultMap;
        }
        String approverId = (String) actingLine.get("approverId");
        if ("PM08".equals(valueOf(docLock.get("erpBizType"))) && !"COOP".equals(actingType)) {
            Map<String, Object> managerParam = new HashMap<>();
            managerParam.put("approverId", approverId);
            managerParam.put("draUserId", docLock.get("draUserId"));
            if ("Y".equals(am11Mapper.selectPm08TeamManagerYn(managerParam))
                    && (apprOpinion == null || apprOpinion.trim().isEmpty())) {
                resultMap.put("resultCode", "500");
                resultMap.put("resultMessage", "신청자의 팀장 결재는 결재처리 의견을 입력해야 합니다.");
                return resultMap;
            }
        }

        // WB24/QM01 업무별 승인 추가값 검증·수집 (협조(COOP) 비구속 확인은 제외)
        Map<String, String> bizApprovalExtra;
        if ("COOP".equals(actingType)) {
            bizApprovalExtra = Collections.emptyMap();
        } else {
            try {
                bizApprovalExtra = buildBizApprovalExtra(docLock, actingLine, userId, paramMap);
            } catch (IllegalArgumentException e) {
                resultMap.put("resultCode", "500");
                resultMap.put("resultMessage", e.getMessage());
                return resultMap;
            }
        }

        // 결재 권한 검증: 본인인지 확인, 본인이 아니면 활성 대결(위임) 설정 검증
        if (!userId.equals(approverId)) {
            Map<String, Object> delegParam = new HashMap<>();
            delegParam.put("originUserId", approverId);
            delegParam.put("delegateUserId", userId);
            Map<String, Object> activeDeleg = am11Mapper.selectActiveDelegation(delegParam);
            if (activeDeleg != null) {
                isDelegate = true;
            } else {
                resultMap.put("resultCode", "500");
                resultMap.put("resultMessage", "결재 처리 권한이 없습니다. (현재 결재자: " + actingLine.get("approverNm") + ")");
                return resultMap;
            }
        }

        paramMap.put("notificationSenderId", userId);
        paramMap.put("notificationSenderNm", userNm == null || userNm.trim().isEmpty()
                ? valueOf(actingLine.get("approverNm")) : userNm);

        // 3. 현재 결재선 승인 처리
        Map<String, Object> updateLineParam = new HashMap<>(paramMap);
        updateLineParam.put("lineSeq", actingSeq);
        updateLineParam.put("lineStatus", "APPROVED");
        updateLineParam.put("apprOpinion", apprOpinion);
        if (isDelegate) {
            updateLineParam.put("delegateYn", "Y");
            updateLineParam.put("actualUserId", userId);
            updateLineParam.put("actualUserNm", userNm);
            Map<String, Object> actualOrg = am11Mapper.selectUserOrgSnapshot(userId);
            if (actualOrg != null) {
                updateLineParam.put("actualDeptId", actualOrg.get("deptId"));
                updateLineParam.put("actualDeptNm", actualOrg.get("deptNm"));
                updateLineParam.put("actualLevelNm", actualOrg.get("levelNm"));
            }
        }
        am11Mapper.updateApprovalLineStatus(updateLineParam);
        // 메모리 lineList 동기화: 방금 승인한 라인을 APPROVED로 반영해야
        // 아래 AGREE 런 잔여판정(hasRemainingAgree)이 현재 라인을 미승인으로 오인해
        // 마지막 합의자 승인 후에도 전진하지 못하는 교착을 방지한다.
        actingLine.put("lineStatus", "APPROVED");

        // AM에서 결재한 동일 결재자 행만 WB20 원본문서에 즉시 반영한다.
        if ("WB20".equals(docLock.get("erpBizType")) || "PM07".equals(docLock.get("erpBizType")) || "PM51".equals(docLock.get("erpBizType")) || "PM52".equals(docLock.get("erpBizType")) || "PM08".equals(docLock.get("erpBizType")) || "CR02".equals(docLock.get("erpBizType")) || "WB24".equals(docLock.get("erpBizType")) || "QM01".equals(docLock.get("erpBizType"))) {
            Map<String, Object> wb20Param = new HashMap<>(paramMap);
            wb20Param.put("erpBizKey", docLock.get("erpBizKey"));
            wb20Param.put("todoId", approverId);
            wb20Param.put("apprOpinion", apprOpinion);
            executeLinkedWb20Approval(docLock, actingLine, approverId, actingSeq, userId, apprOpinion, bizApprovalExtra);
            paramMap.put("linkedWb20", true);
        }

        // 4. lineType 분기: COOP/POST/(APPR+AGREE 단계) 처리
        String nextDocStatus = null;
        Map<String, Object> nextLine = null;
        Map<String, Object> nextPostLine = null;
        List<Map<String, Object>> openedLines = new ArrayList<>();

        if ("COOP".equals(actingType)) {
            // 협조(비구속): 이력만 기록, 문서·WB20 마스터 상태 전진 없음
            nextDocStatus = docStatus;
            resultMap.put("resultMessage", "협조 의견이 등록되었습니다.");
        } else if ("POST".equals(actingType)) {
            // 후결(단건): 다음 구속 라인 또는 완료
            for (Map<String, Object> line : lineList) {
                int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
                String type = lineTypeOf(line);
                String status = (String) line.get("lineStatus");
                if (seq > actingSeq && !("REF".equals(type) || "POST".equals(type) || "COOP".equals(type))
                        && ("READY".equals(status) || "PENDING".equals(status))) {
                    nextLine = line;
                    break;
                }
            }

            if (nextLine != null) {
                nextDocStatus = "PROGRESS";
                int nextSeq = Integer.parseInt(String.valueOf(nextLine.get("lineSeq")));
                openedLines = openStepAt(docId, nextSeq, lineList, paramMap);

                Map<String, Object> docStatusParam = new HashMap<>(paramMap);
                docStatusParam.put("nextStatus", nextDocStatus);
                docStatusParam.put("currLineSeq", nextSeq);
                docStatusParam.put("currApproverId", nextLine.get("approverId"));
                docStatusParam.put("currApproverNm", nextLine.get("approverNm"));
                am11Mapper.updateApprovalDocStatus(docStatusParam);
                resultMap.put("resultMessage", "승인 처리되었습니다. 다음 결재자에게 전달되었습니다.");
            } else {
                int pendingBindingCount = am11Mapper.selectPendingBindingLineCount(paramMap);
                if (pendingBindingCount == 0) {
                    nextDocStatus = "COMPLETED";
                    openedLines = openEligibleCoopLines(lineList, paramMap);
                    Map<String, Object> docStatusParam = new HashMap<>(paramMap);
                    docStatusParam.put("nextStatus", nextDocStatus);
                    docStatusParam.put("currLineSeq", actingSeq);
                    docStatusParam.put("currApproverId", "");
                    docStatusParam.put("currApproverNm", "");
                    am11Mapper.updateApprovalDocStatus(docStatusParam);
                    resultMap.put("resultMessage", "최종 승인 완료되었습니다.");
                } else {
                    nextDocStatus = "PROGRESS";
                    logger.warn("사후결재 완료 후에도 구속 라인에 미승인 라인이 남음 (docId={}, pendingCount={})", docId, pendingBindingCount);
                    resultMap.put("resultMessage", "처리되었습니다.");
                }
            }
        } else {
            // APPR 또는 AGREE: 새 단계 모델 (단계 = APPR/AGREE 헤드 + 뒤따르는 연속 AGREE)
            // 단계 헤드 = 현재 단계 헤드 포인터(openStepAt이 APPR 헤드 seq로 M01.CURR_LINE_SEQ에 세팅함).
            // 역방향 탐색 방식은 (1) AGREE에서 앞 APPR을 헤드로 안 잡아 합의만 승인해도 전진하거나
            // (2) APPR 헤드에서 앞 단계 APPR을 잘못 합치는 버그가 있어, currLineSeq를 그대로 단계 헤드로 사용한다.
            int stepHeadSeq = currLineSeq;

            // 단계 멤버 수집: stepHeadSeq 라인 + stepHeadSeq 다음부터 연속 AGREE
            List<Map<String, Object>> stepMembers = new ArrayList<>();
            Map<String, Object> stepHeadLine = null;
            for (Map<String, Object> line : lineList) {
                int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
                if (seq == stepHeadSeq) {
                    stepHeadLine = line;
                    stepMembers.add(line);
                    break;
                }
            }

            if (stepHeadLine != null) {
                for (Map<String, Object> line : lineList) {
                    int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
                    String type = lineTypeOf(line);
                    if (seq > stepHeadSeq) {
                        if ("AGREE".equals(type)) {
                            stepMembers.add(line);
                        } else if (!isNonBindingStepSkipType(type)) {
                            break;
                        }
                    }
                }
            }

            // 단계 멤버 전부 APPROVED 여부 확인
            boolean allApproved = true;
            for (Map<String, Object> member : stepMembers) {
                String status = (String) member.get("lineStatus");
                if (!"APPROVED".equals(status)) {
                    allApproved = false;
                    break;
                }
            }

            // 안전장치: 메모리 판정은 미승인인데 DB 에는 미처리(READY/PENDING) 구속 라인이 하나도 없으면
            // 실제로는 모든 라인이 승인된 것이다(메모리 라인 상태 불일치). 이 경우 완료 판정을 이어서 진행한다.
            // (아래 L729 의 '미승인 구속 라인 여부 확인' 과 같은 기준을 사용한다.)
            if (!allApproved && am11Mapper.selectPendingBindingLineCount(paramMap) == 0) {
                logger.warn("결재 단계 메모리 판정과 DB 불일치(DB 미처리 구속 라인 0건) - 완료 판정으로 보정: docId={}, actingSeq={}, stepHeadSeq={}", docId, actingSeq, stepHeadSeq);
                allApproved = true;
            }

            if (!allApproved) {
                // 미승인 라인 남음: PROGRESS 유지, 아직 PENDING인 첫 단계 멤버로 포인터 이동(기승인 헤드가 대기함에 남지 않도록)
                nextDocStatus = "PROGRESS";
                // 순번 기준 협조 개방: 방금 승인된 라인 뒤에 있고 이후 미승인 구속 라인이 없는 COOP를 즉시 PENDING으로 개방
                openedLines = openEligibleCoopLines(lineList, paramMap);
                if (logger.isInfoEnabled()) {
                    StringBuilder stepInfo = new StringBuilder();
                    for (Map<String, Object> member : stepMembers) {
                        stepInfo.append("[seq=").append(member.get("lineSeq")).append(",type=").append(lineTypeOf(member))
                                .append(",status=").append(member.get("lineStatus")).append(",approver=").append(member.get("approverId")).append("]");
                    }
                    logger.info("결재 단계 잔여 대기 판정: docId={}, actingSeq={}, stepHeadSeq={}, members={}", docId, actingSeq, stepHeadSeq, stepInfo);
                }
                Map<String, Object> nextPendingMember = stepHeadLine;
                for (Map<String, Object> member : stepMembers) {
                    if ("PENDING".equals(member.get("lineStatus"))) {
                        nextPendingMember = member;
                        break;
                    }
                }
                resultMap.put("resultMessage", "처리되었습니다. 잔여 결재/합의자 대기 중입니다.");
                Map<String, Object> docStatusParam = new HashMap<>(paramMap);
                docStatusParam.put("nextStatus", nextDocStatus);
                docStatusParam.put("currLineSeq", nextPendingMember.get("lineSeq"));
                docStatusParam.put("currApproverId", nextPendingMember.get("approverId"));
                docStatusParam.put("currApproverNm", nextPendingMember.get("approverNm"));
                am11Mapper.updateApprovalDocStatus(docStatusParam);
            } else {
                // 단계 멤버 전부 APPROVED: 다음 단계 탐색
                int stepMaxSeq = stepHeadSeq;
                for (Map<String, Object> member : stepMembers) {
                    int seq = Integer.parseInt(String.valueOf(member.get("lineSeq")));
                    if (seq > stepMaxSeq) stepMaxSeq = seq;
                }

                // 다음 구속 라인 탐색 (APPR/AGREE만, COOP/REF/POST 제외)
                nextLine = null;
                for (Map<String, Object> line : lineList) {
                    int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
                    String type = lineTypeOf(line);
                    String status = (String) line.get("lineStatus");
                    if (seq > stepMaxSeq && ("APPR".equals(type) || "AGREE".equals(type))
                            && ("READY".equals(status) || "PENDING".equals(status))) {
                        nextLine = line;
                        break;
                    }
                }

                if (nextLine != null) {
                    nextDocStatus = "PROGRESS";
                    int nextSeq = Integer.parseInt(String.valueOf(nextLine.get("lineSeq")));

                    // openStepAt이 다음 구속 단계(APPR+연속 AGREE)와 순번 도래 협조(COOP)를 함께 개방한다.
                    openedLines = openStepAt(docId, nextSeq, lineList, paramMap);

                    Map<String, Object> docStatusParam = new HashMap<>(paramMap);
                    docStatusParam.put("nextStatus", nextDocStatus);
                    docStatusParam.put("currLineSeq", nextSeq);
                    docStatusParam.put("currApproverId", nextLine.get("approverId"));
                    docStatusParam.put("currApproverNm", nextLine.get("approverNm"));
                    am11Mapper.updateApprovalDocStatus(docStatusParam);
                    resultMap.put("resultMessage", "승인 처리되었습니다. 다음 결재자에게 전달되었습니다.");
                } else {
                    // 다음 구속 라인 없음: 미승인 구속 라인 여부 확인
                    int pendingBindingCount = am11Mapper.selectPendingBindingLineCount(paramMap);
                    if (pendingBindingCount == 0) {
                        // POST 탐색
                        nextPostLine = null;
                        for (Map<String, Object> line : lineList) {
                            int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
                            String type = lineTypeOf(line);
                            String status = (String) line.get("lineStatus");
                            if ("POST".equals(type) && ("READY".equals(status) || (seq > stepMaxSeq && "PENDING".equals(status)))) {
                                nextPostLine = line;
                                break;
                            }
                        }

                        if (nextPostLine != null) {
                            nextDocStatus = "POST_PROGRESS";
                            int postSeq = Integer.parseInt(String.valueOf(nextPostLine.get("lineSeq")));

                            openedLines = openStepAt(docId, postSeq, lineList, paramMap);

                            Map<String, Object> docStatusParam = new HashMap<>(paramMap);
                            docStatusParam.put("nextStatus", nextDocStatus);
                            docStatusParam.put("currLineSeq", postSeq);
                            docStatusParam.put("currApproverId", nextPostLine.get("approverId"));
                            docStatusParam.put("currApproverNm", nextPostLine.get("approverNm"));
                            am11Mapper.updateApprovalDocStatus(docStatusParam);
                            resultMap.put("resultMessage", "승인 완료되었습니다. 사후결재(후결) 단계로 전환되었습니다.");
                        } else {
                            nextDocStatus = "COMPLETED";
                            openedLines = openEligibleCoopLines(lineList, paramMap);
                            Map<String, Object> docStatusParam = new HashMap<>(paramMap);
                            docStatusParam.put("nextStatus", nextDocStatus);
                            docStatusParam.put("currLineSeq", stepMaxSeq);
                            docStatusParam.put("currApproverId", "");
                            docStatusParam.put("currApproverNm", "");
                            am11Mapper.updateApprovalDocStatus(docStatusParam);
                            resultMap.put("resultMessage", "최종 승인 완료되었습니다.");
                        }
                    } else {
                        nextDocStatus = "PROGRESS";
                        logger.warn("결재 진행 중에도 구속 라인에 미승인 라인이 남음 (docId={}, pendingCount={})", docId, pendingBindingCount);
                        resultMap.put("resultMessage", "처리되었습니다.");
                    }
                }
            }
        }

        // 5. 결재 이력 기록
        paramMap.put("actType", isDelegate ? "DELEGATE" : "APPROVE");
        paramMap.put("prevStatus", docStatus);
        paramMap.put("nextStatus", nextDocStatus);
        paramMap.put("actOpinion", apprOpinion);
        am11Mapper.insertApprovalHist(paramMap);
        writeAudit(paramMap, docLock, isDelegate ? "DELEGATE" : "APPROVE", isDelegate ? "대결 승인" : "결재 승인");

        // 6. ERP 사후처리 및 알림 큐/이벤트 발행
        // 본문 승인 완료 시점(일반 결재 완료 시) 또는 최종 완료 시점에 ERP 사후처리 실행 (이미 COMPLETED인 문서의 후행 COOP 확인 시 재실행 방지)
        boolean pm08Document = "PM08".equals(docLock.get("erpBizType"));
        if (!"COMPLETED".equals(docStatus) && (pm08Document ? "COMPLETED".equals(nextDocStatus)
                : !"POST_PROGRESS".equals(docStatus) && ("COMPLETED".equals(nextDocStatus) || "POST_PROGRESS".equals(nextDocStatus)))) {
            String erpBizType = (docInfo != null) ? (String) docInfo.get("erpBizType") : null;
            try {
                postProcessorRegistry.processCompleted(erpBizType, docInfo, paramMap);
            } catch (Exception e) {
                logger.error("ERP 사후 연동 실패 (보상 큐 Enqueue): docId={}, erpBizType={}", docId, erpBizType, e);
                try {
                    String payloadJson = objectMapper.writeValueAsString(docInfo);
                    Map<String, Object> compParam = new HashMap<>(paramMap);
                    compParam.put("docId", docId);
                    compParam.put("erpBizType", erpBizType);
                    compParam.put("erpBizKey", docInfo != null ? (String) docInfo.get("erpBizKey") : "");
                    compParam.put("execType", "APPROVE_COMPLETE");
                    compParam.put("payloadJson", payloadJson);
                    compParam.put("errMsg", e.getMessage());
                    approvalQueueSvc.enqueueErpCompensation(compParam);
                } catch (Exception ce) {
                    logger.error("ERP 보상 큐 등록 실패 (원자적 롤백 트리거): docId={}", docId, ce);
                    throw new RuntimeException("ERP 보상 큐 등록 실패로 인해 결재 처리가 롤백되었습니다: " + ce.getMessage(), ce);
                }
            }

            // 기안자 최종 완료 알림 큐 적재
            try {
                Map<String, Object> notifParam = new HashMap<>();
                copyApprovalTodoIdentity(paramMap, docLock);
                notifParam.put("docId", docId);
                notifParam.put("eventType", "COMPLETE");
                notifParam.put("receiverId", docLock.get("draUserId"));
                notifParam.put("receiverNm", docInfo != null ? docInfo.get("draUserNm") : "");
                notifParam.put("notifChannel", "KAKAO");
                notifParam.put("notifTitle", "[" + docLock.get("docNo") + "] 결재가 최종 승인되었습니다");
                notifParam.put("notifMsg", "상신하신 문서가 최종 승인 완료되었습니다: " + (docInfo != null ? docInfo.get("docTitle") : ""));
                enqueueApprovalNotification(notifParam, paramMap);
            } catch (Exception ne) {
                logger.warn("최종 승인 알림 큐 적재 경고: docId={}", docId, ne);
            }

            // Fix B: 완료 통지 식별자 보강 (enqueue 스킵된 경우 이벤트만 수신되도록)
            if (paramMap.get("todoDiv2CodeId") == null || valueOf(paramMap.get("todoDiv2CodeId")).isEmpty()) {
                if (actingLine != null && actingLine.get("wb20Div2CodeId") != null) {
                    paramMap.put("todoDiv2CodeId", valueOf(actingLine.get("wb20Div2CodeId")));
                }
            }

            eventPublisher.publishEvent(new ApprovalEvent(
                "COMPLETE", docId, (String) docLock.get("docNo"), (String) paramMap.get("docTitle"),
                (String) docLock.get("draUserId"), docInfo != null ? (String) docInfo.get("draUserNm") : "", "", "", paramMap
            ));

            // 최종 승인 시점에 순번이 도래하여 새로 열린 후행 협조(COOP)가 있으면 알림 발송
            if (!openedLines.isEmpty()) {
                try {
                    for (Map<String, Object> line : openedLines) {
                        if (!"COOP".equals(lineTypeOf(line))) {
                            continue;
                        }
                        Map<String, Object> lineSource = new HashMap<>(paramMap);
                        if (line.get("wb20TodoNo") != null) lineSource.put("wb20TodoNo", line.get("wb20TodoNo"));
                        if (line.get("wb20Div2CodeId") != null) lineSource.put("todoDiv2CodeId", line.get("wb20Div2CodeId"));
                        if ("PM07".equals(docLock.get("erpBizType"))) {
                            eventPublisher.publishEvent(new ApprovalEvent(
                                "COOP_REQUEST", docId, (String) docLock.get("docNo"), (String) paramMap.get("docTitle"),
                                (String) docLock.get("draUserId"), docInfo != null ? (String) docInfo.get("draUserNm") : "",
                                (String) line.get("approverId"), (String) line.get("approverNm"), lineSource
                            ));
                            continue;
                        }
                        Map<String, Object> coopNotif = new HashMap<>();
                        coopNotif.put("docId", docId);
                        coopNotif.put("eventType", "APPROVE_NEXT");
                        coopNotif.put("receiverId", line.get("approverId"));
                        coopNotif.put("receiverNm", line.get("approverNm"));
                        coopNotif.put("notifChannel", "KAKAO");
                        coopNotif.put("notifTitle", "[" + docLock.get("docNo") + "] 협조 요청 문서가 도착했습니다");
                        coopNotif.put("notifMsg", "협조(의견) 요청이 도착했습니다. 문서를 확인하여 협조 의견을 등록해 주십시오.");
                        enqueueApprovalNotification(coopNotif, lineSource);
                    }
                } catch (Exception ne) {
                    logger.warn("완료 시점 후행 협조 알림 적재 경고: docId={}", docId, ne);
                }
            }
        } else if (!openedLines.isEmpty() && ("PROGRESS".equals(nextDocStatus) || "POST_PROGRESS".equals(nextDocStatus))) {
            // openStepAt이 반환한 라인들(AGREE 런 또는 단건 + 순번 도래 COOP)에 대해 알림 발행
            String notifTitle, notifMsg;
            if ("POST_PROGRESS".equals(nextDocStatus)) {
                notifTitle = "[" + docLock.get("docNo") + "] 사후결재(후결) 요청 문서가 도착했습니다";
                notifMsg = "전결 후 사후결재(후결) 순번이 도래하였습니다.";
            } else {
                notifTitle = "[" + docLock.get("docNo") + "] 결재 대기 문서가 도착했습니다";
                notifMsg = "결재 순번이 도래하였습니다. 문서를 확인하십시오.";
            }

            try {
                Object firstApproverId = openedLines.get(0).get("approverId");
                for (Map<String, Object> line : openedLines) {
                    boolean isCoopLine = "COOP".equals(lineTypeOf(line));
                    // 리스너 APPROVE_NEXT 이벤트가 firstLine 에게 10009 로 발송하므로 평문 중복 적재 제외
                    if (!isCoopLine && firstApproverId != null && firstApproverId.equals(line.get("approverId"))) {
                        continue;
                    }
                    Map<String, Object> lineSource = new HashMap<>(paramMap);
                    if (line.get("wb20TodoNo") != null) lineSource.put("wb20TodoNo", line.get("wb20TodoNo"));
                    if (line.get("wb20Div2CodeId") != null) lineSource.put("todoDiv2CodeId", line.get("wb20Div2CodeId"));
                    if (isCoopLine && "PM07".equals(docLock.get("erpBizType"))) {
                        eventPublisher.publishEvent(new ApprovalEvent(
                            "COOP_REQUEST", docId, (String) docLock.get("docNo"), (String) paramMap.get("docTitle"),
                            (String) docLock.get("draUserId"), docInfo != null ? (String) docInfo.get("draUserNm") : "",
                            (String) line.get("approverId"), (String) line.get("approverNm"), lineSource
                        ));
                        continue;
                    }
                    Map<String, Object> notifParam = new HashMap<>();
                    notifParam.put("docId", docId);
                    notifParam.put("eventType", "APPROVE_NEXT");
                    notifParam.put("receiverId", line.get("approverId"));
                    notifParam.put("receiverNm", line.get("approverNm"));
                    notifParam.put("notifChannel", "KAKAO");
                    // 협조(COOP)는 비구속 의견 요청이므로 결재 순번 문구와 구분하여 발송
                    notifParam.put("notifTitle", isCoopLine
                            ? "[" + docLock.get("docNo") + "] 협조 요청 문서가 도착했습니다" : notifTitle);
                    notifParam.put("notifMsg", isCoopLine
                            ? "협조(의견) 요청이 도착했습니다. 문서를 확인하여 협조 의견을 등록해 주십시오." : notifMsg);
                    enqueueApprovalNotification(notifParam, lineSource);
                }
            } catch (Exception ne) {
                logger.warn("개별 결재자 알림 큐 적재 경고: docId={}", docId, ne);
            }

            // Event: 구속 단계(또는 POST)가 새로 열린 경우 첫 라인 기준으로 발행 (COOP 단독 개방 시 중복 요청 방지)
            if (!openedLines.isEmpty() && !"COOP".equals(lineTypeOf(openedLines.get(0)))) {
                Map<String, Object> firstLine = openedLines.get(0);
                paramMap.put("currLineSeq", firstLine.get("lineSeq"));
                if (firstLine.get("wb20Div2CodeId") != null) {
                    paramMap.put("todoDiv2CodeId", firstLine.get("wb20Div2CodeId"));
                }
                // Fix A: 리치알림 sanctnSn/div2 불일치 버그 수정
                // 다음 결재자의 실제 WB20 순번과 div2를 listener에 전달하여 bm18 조회 정확성 보장
                if (firstLine.get("wb20SanctnSn") != null) {
                    paramMap.put("rcvSanctnSn", firstLine.get("wb20SanctnSn"));
                }
                if (firstLine.get("wb20Div2CodeId") != null) {
                    paramMap.put("rcvTodoDiv2CodeId", firstLine.get("wb20Div2CodeId"));
                }
                eventPublisher.publishEvent(new ApprovalEvent(
                    "APPROVE_NEXT", docId, (String) docLock.get("docNo"), (String) paramMap.get("docTitle"),
                    (String) docLock.get("draUserId"), docInfo != null ? (String) docInfo.get("draUserNm") : (String) paramMap.get("draUserNm"),
                    (String) firstLine.get("approverId"), (String) firstLine.get("approverNm"), paramMap
                ));
            }
        }

        resultMap.put("docId", docId);
        resultMap.put("nextStatus", nextDocStatus);
        resultMap.put("resultCode", "200");
        if (!resultMap.containsKey("resultMessage")) {  // COOP/AGREE 분기에서 이미 설정됨
            if ("POST_PROGRESS".equals(nextDocStatus)) {
                resultMap.put("resultMessage", "승인 완료되었습니다. 사후결재(후결) 단계로 전환되었습니다.");
            } else if ("PROGRESS".equals(nextDocStatus)) {
                resultMap.put("resultMessage", "승인 처리되었습니다. 다음 결재자에게 전달되었습니다.");
            } else if ("COMPLETED".equals(nextDocStatus)) {
                resultMap.put("resultMessage", "최종 승인 완료되었습니다.");
            } else {
                resultMap.put("resultMessage", "처리되었습니다.");
            }
        }

        // 7. 실시간 SSE 알림 및 결재 건수 카운트 갱신 트리거
        if (sseNotificationService != null) {
            try {
                String coCd = String.valueOf(paramMap.get("coCd") != null ? paramMap.get("coCd") : "GUN");
                String draUserId = (String) docLock.get("draUserId");
                List<String> nextBindingApproverIds = new ArrayList<>();
                List<String> relatedSseIds = new ArrayList<>();
                relatedSseIds.add(userId);
                if (draUserId != null && !draUserId.isEmpty() && !relatedSseIds.contains(draUserId)) {
                    relatedSseIds.add(draUserId);
                }

                if (!openedLines.isEmpty()) {
                    for (Map<String, Object> line : openedLines) {
                        String lType = lineTypeOf(line);
                        String lApproverId = valueOf(line.get("approverId"));
                        if (lApproverId.isEmpty()) continue;
                        if (!relatedSseIds.contains(lApproverId)) {
                            relatedSseIds.add(lApproverId);
                        }
                        if (!"REF".equals(lType) && !"COOP".equals(lType) && !nextBindingApproverIds.contains(lApproverId)) {
                            nextBindingApproverIds.add(lApproverId);
                        }
                    }
                } else if (nextLine != null && !valueOf(nextLine.get("approverId")).isEmpty()) {
                    String nextId = valueOf(nextLine.get("approverId"));
                    nextBindingApproverIds.add(nextId);
                    if (!relatedSseIds.contains(nextId)) {
                        relatedSseIds.add(nextId);
                    }
                }

                if (!nextBindingApproverIds.isEmpty()) {
                    Map<String, Object> notiInfo = new HashMap<>();
                    String senderId = docLock.get("draUserId") != null ? String.valueOf(docLock.get("draUserId")) : userId;
                    notiInfo.put("senderNm", senderNameResolver.resolveSenderNm(docInfo != null ? (String) docInfo.get("draUserNm") : null, null, senderId));
                    notiInfo.put("senderId", senderId);
                    notiInfo.put("todoTitl", paramMap.get("docTitle"));
                    notiInfo.put("todoDiv2Nm", docInfo != null && docInfo.get("docNm") != null ? docInfo.get("docNm") : "전자결재");
                    notiInfo.put("todoDiv2CodeId", paramMap.get("todoDiv2CodeId"));
                    notiInfo.put("todoNo", docLock.get("erpBizKey"));
                    notiInfo.put("actionType", "NEW_APPROVAL");

                    sseNotificationService.triggerSequentialApprovalNoti(
                        coCd,
                        nextBindingApproverIds,
                        notiInfo,
                        relatedSseIds.toArray(new String[0])
                    );
                } else {
                    // 최종 완료(또는 후행 COOP만 개방) / 대기 결재자 없음: 관련자 건수 갱신
                    sseNotificationService.triggerCountUpdate(coCd, relatedSseIds.toArray(new String[0]));
                }
            } catch (Exception sseEx) {
                logger.warn("AM 승인 후 SSE 알림 트리거 실패 (비구속 예외 방어): docId={}", docId, sseEx);
            }
        }

        return resultMap;
    }

    @Override
    public Map<String, Object> rejectDocument(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        String docId = (String) paramMap.get("docId");
        String userId = (String) paramMap.get("userId");
        String apprOpinion = (String) paramMap.get("apprOpinion");
        if (paramMap.get("pgmId") == null || String.valueOf(paramMap.get("pgmId")).trim().isEmpty()) {
            paramMap.put("pgmId", "AM11_REJECT");
        }

        if (apprOpinion == null || apprOpinion.trim().isEmpty()) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "반려 사유(의견)를 반드시 입력해야 합니다.");
            return resultMap;
        }

        // 문서 Lock
        Map<String, Object> docLock = am11Mapper.selectApprovalDocForUpdate(paramMap);
        if (docLock == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "결재 대상 문서를 찾을 수 없습니다.");
            return resultMap;
        }

        reconcileCompletedDocStatusIfNeeded(paramMap, docLock);
        String docStatus = (String) docLock.get("docStatus");
        if (!"REQUEST".equals(docStatus) && !"PROGRESS".equals(docStatus)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "진행 중인 결재 문서만 반려할 수 있습니다.");
            return resultMap;
        }

        if (!isCurrentApprovalActor(paramMap, docLock)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 결재자 또는 대결자만 반려할 수 있습니다.");
            return resultMap;
        }

        // 결재선 목록 및 현재자(acting line) 판정
        List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(paramMap);
        Map<String, Object> actingLine = null;
        boolean isDelegate = false;

        // 1차: 직접 소유
        for (Map<String, Object> line : lineList) {
            String status = (String) line.get("lineStatus");
            if ("PENDING".equals(status)) {
                String approverId = (String) line.get("approverId");
                if (userId.equals(approverId)) {
                    actingLine = line;
                    break;
                }
            }
        }

        // 2차: 대결(위임) 소유
        if (actingLine == null) {
            for (Map<String, Object> line : lineList) {
                String status = (String) line.get("lineStatus");
                if ("PENDING".equals(status)) {
                    String approverId = (String) line.get("approverId");
                    Map<String, Object> delegParam = new HashMap<>();
                    delegParam.put("originUserId", approverId);
                    delegParam.put("delegateUserId", userId);
                    Map<String, Object> activeDeleg = am11Mapper.selectActiveDelegation(delegParam);
                    if (activeDeleg != null) {
                        actingLine = line;
                        isDelegate = true;
                        break;
                    }
                }
            }
        }

        if (actingLine == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 결재자 정보를 찾을 수 없습니다.");
            return resultMap;
        }

        int actingSeq = Integer.parseInt(String.valueOf(actingLine.get("lineSeq")));
        String actingType = lineTypeOf(actingLine);

        // 협조(COOP)/참조(REF)는 결재권한이 없어 반려 권한도 없다. 확인/승인만 가능.
        if ("COOP".equals(actingType) || "REF".equals(actingType) || "REFERENCE".equals(actingType)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "협조/참조자는 반려 권한이 없습니다. (확인/승인만 가능)");
            return resultMap;
        }

        // 결재선 반려 업데이트 (대결 시 실제 반려자 스냅샷 포함)
        Map<String, Object> updateLineParam = new HashMap<>(paramMap);
        updateLineParam.put("lineSeq", actingSeq);
        updateLineParam.put("lineStatus", "REJECTED");
        String actualRejecterNm = valueOf(paramMap.get("userNm"));
        if (isDelegate) {
            updateLineParam.put("delegateYn", "Y");
            updateLineParam.put("actualUserId", userId);
            Map<String, Object> actualOrg = am11Mapper.selectUserOrgSnapshot(userId);
            if (actualOrg != null) {
                if (actualRejecterNm.isEmpty()) {
                    actualRejecterNm = valueOf(actualOrg.get("userNm"));
                }
                updateLineParam.put("actualUserNm", actualRejecterNm);
                updateLineParam.put("actualDeptId", actualOrg.get("deptId"));
                updateLineParam.put("actualDeptNm", actualOrg.get("deptNm"));
                updateLineParam.put("actualLevelNm", actualOrg.get("levelNm"));
            } else {
                updateLineParam.put("actualUserNm", actualRejecterNm);
            }
        }
        am11Mapper.updateApprovalLineStatus(updateLineParam);

        // lineType 분기
        if ("COOP".equals(actingType)) {
            // 협조: 해당 라인만 REJECTED, 문서 마스터 불변, WB20 전파 없음
            resultMap.put("resultCode", "200");
            resultMap.put("resultMessage", "협조 의견이 반려되었습니다. (문서 상태 불변)");
        } else {
            // APPR 또는 AGREE: 문서 마스터 상태 REJECTED 업데이트
            Map<String, Object> docStatusParam = new HashMap<>(paramMap);
            docStatusParam.put("nextStatus", "REJECTED");
            docStatusParam.put("currLineSeq", actingSeq);
            docStatusParam.put("currApproverId", "");
            docStatusParam.put("currApproverNm", "");
            am11Mapper.updateApprovalDocStatus(docStatusParam);

            // AM 반려도 원본 WB20의 동일 결재행과 업무 후처리를 반드시 같은 트랜잭션으로 처리한다.
            // APPR·AGREE 공통 전파: 반려자 본인(approverId/userId) 기준으로 WB20 원본행을 찾아 반려한다.
            // (과거 AGREE 스킵 사유였던 "currApproverId 주키 실패"는 find-line을 본인 기준으로 바꿔 해소됨.
            //  관리부서 2번(AGREE) 반려 시 WB20 라인·업무마스터 미반영 desync를 막기 위해 AGREE도 전파)
            {
                String erpBizKey = valueOf(docLock.get("erpBizKey"));
                String coCd = valueOf(docLock.get("coCd"));
                if (!erpBizKey.isEmpty() && !coCd.isEmpty()) {
                    String actingWbDiv1 = valueOf(actingLine.get("wb20Div1CodeId"));
                    String actingWbDiv2 = valueOf(actingLine.get("wb20Div2CodeId"));
                    Map<String, String> wbQuery = new HashMap<>();
                    wbQuery.put("todoNo", erpBizKey);
                    wbQuery.put("coCd", coCd);
                    if (!actingWbDiv2.isEmpty()) {
                        wbQuery.put("todoDiv2CodeId", actingWbDiv2);
                    }
                    // ETC_FIELD2(차수)는 CR02에서만 사용되므로 CR02 문서일 때만 histNo로 한정한다.
                    String docHistNo = valueOf(docLock.get("histNo"));
                    if ("CR02".equals(valueOf(docLock.get("erpBizType"))) && !docHistNo.isEmpty()) {
                        wbQuery.put("histNo", docHistNo);
                    }
                    List<Map<String, String>> wbLines = wb20Svc.selectGetApprovalList(wbQuery);
                    Map<String, String> currentWbLine = null;
                    String approverIdStr = valueOf(actingLine.get("approverId"));
                    // WB20 라인의 식별 기준은 TODO_DIV2_CODE_ID + TODO_ID + TODO_NO + ETC_FIELD2(histNo)이다.
                    // TODO_KEY는 수정 시 바뀔 수 있어 고유키로 쓰지 않는다(AM에 보관된 값이 stale해질 수 있음).
                    // TODO_NO/ETC_FIELD2는 위 조회(wbQuery)로 한정하고, 여기서는 단계(DIV2)+결재자(TODO_ID)로 특정한다.
                    for (Map<String, String> row : wbLines) {
                        if (!(approverIdStr.equalsIgnoreCase(row.get("todoId")) || userId.equalsIgnoreCase(row.get("todoId")))
                                || "Y".equals(row.get("sanctnSttus"))) {
                            continue;
                        }
                        // TODO_DIV1_CODE_ID(결재/공유)도 함께 맞춘다. 일부 기존 API는 DIV1까지 전달돼야 처리된다.
                        if (!actingWbDiv1.isEmpty() && !actingWbDiv1.equals(valueOf(row.get("todoDiv1CodeId")))) {
                            continue;
                        }
                        if (!actingWbDiv2.isEmpty() && !actingWbDiv2.equals(valueOf(row.get("todoDiv2CodeId")))) {
                            continue;
                        }
                        currentWbLine = row;
                        break;
                    }
                    if (currentWbLine == null) {
                        throw new IllegalStateException("원본 WB20 결재행을 찾을 수 없어 반려를 취소했습니다.");
                    }
                    Map<String, String> wbReject = new HashMap<>(currentWbLine);
                    wbReject.put("coCd", coCd);
                    wbReject.put("todoId", currentWbLine.get("todoId"));
                    wbReject.put("rejectOpinion", apprOpinion);
                    wbReject.put("userId", userId);
                    wbReject.put("pgmId", "AM1201P01");
                    wbReject.put("amLinkedApproval", "Y");
                    Map<String, String> wbResult = wb20Svc.rejectApprovalLine(wbReject);
                    String rejectCnt = wbResult != null
                            ? (wbResult.get("resultCount") != null ? wbResult.get("resultCount") : wbResult.get("RESULT_COUNT"))
                            : null;
                    if (!"1".equals(rejectCnt)) {
                        throw new IllegalStateException("원본 WB20 반려 처리에 실패하여 롤백했습니다.");
                    }
                    paramMap.put("linkedWb20", true);
                }
            }
            resultMap.put("resultCode", "200");
            resultMap.put("resultMessage", "문서가 반려 처리되었습니다.");
        }

        // COOP 아닐 때만 이력/ERP/알림 처리 (COOP는 문서 상태 변경 없음)
        if (!"COOP".equals(actingType)) {
            // 이력 기록
            paramMap.put("actType", "REJECT");
            paramMap.put("prevStatus", docStatus);
            paramMap.put("nextStatus", "REJECTED");
            paramMap.put("actOpinion", apprOpinion);
            paramMap.put("rejectOpinion", apprOpinion);
            String rejectUserNm = valueOf(actingLine.get("approverNm"));
            if (isDelegate && !actualRejecterNm.isEmpty()) {
                rejectUserNm = actualRejecterNm + " (대결: " + rejectUserNm + ")";
            }
            paramMap.put("rejectUserNm", rejectUserNm);
            am11Mapper.insertApprovalHist(paramMap);
            writeAudit(paramMap, docLock, "REJECT", "결재 반려: " + ApprovalSecurityUtil.maskSensitiveData(apprOpinion));

            // ERP 사후처리 (구속 반려)
            Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(paramMap);
            String erpBizType = (docInfo != null) ? (String) docInfo.get("erpBizType") : null;
            postProcessorRegistry.processRejected(erpBizType, docInfo, paramMap);

            // Fix C: 반려 통지 식별자 보강 (enqueue 스킵된 경우 이벤트만 수신되도록)
            copyApprovalNotificationMetadata(paramMap, docLock, docInfo,
                    actingLine != null ? actingLine.get("wb20Div2CodeId") : null);

            eventPublisher.publishEvent(new ApprovalEvent(
                "REJECT", docId, (String) docLock.get("docNo"), docInfo != null ? (String) docInfo.get("docTitle") : "",
                (String) docLock.get("draUserId"), docInfo != null ? (String) docInfo.get("draUserNm") : "", "", "", paramMap
            ));
        }

        // SSE 알림 및 카운트 갱신 트리거 (반려 시 관련자 카운트 갱신)
        if (sseNotificationService != null) {
            try {
                String coCd = String.valueOf(paramMap.get("coCd") != null ? paramMap.get("coCd") : "GUN");
                String draUserId = (String) docLock.get("draUserId");
                sseNotificationService.triggerCountUpdate(coCd, userId, draUserId);
            } catch (Exception sseEx) {
                logger.warn("AM 반려 후 SSE 카운트 갱신 실패: docId={}", docId, sseEx);
            }
        }

        resultMap.put("docId", docId);
        return resultMap;
    }

    private String valueOf(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    /**
     * lineType을 정규화: null이거나 공백이면 'APPR' 반환
     */
    private String lineTypeOf(Map<String, Object> line) {
        if (line == null) return "APPR";
        Object val = line.get("lineType");
        if (val == null || "".equals(String.valueOf(val).trim())) {
            return "APPR";
        }
        return String.valueOf(val).trim();
    }

    private boolean isRefLineType(String lineType) {
        return "REF".equals(lineType) || "REFERENCE".equals(lineType);
    }

    /** 병렬 단계(APPR+연속 AGREE) 경계를 끊지 않고 건너뛰는 비구속 라인 유형 여부. */
    private boolean isNonBindingStepSkipType(String lineType) {
        return "COOP".equals(lineType) || "REF".equals(lineType) || "REFERENCE".equals(lineType);
    }

    /**
     * 결재 진행 이력 판정: 구속(APPR/AGREE) 라인 중 처리완료(APPROVED/REJECTED/ARBIT)가 하나라도 있으면 true.
     * 커서 위치(currLineSeq)로 판정하면 앞쪽 COOP/REF 라인만으로도 진행으로 오인하므로 라인 상태로 판단한다.
     * COOP/REF/POST 처리는 진행으로 보지 않는다. 상신 시 선승인(sourceApproved) 구속 라인도 APPROVED로 포함된다.
     */
    private boolean hasBindingApprovalHistory(List<Map<String, Object>> lineList) {
        if (lineList == null) return false;
        for (Map<String, Object> line : lineList) {
            String t = lineTypeOf(line);
            if (!"APPR".equals(t) && !"AGREE".equals(t)) continue;
            String status = valueOf(line.get("lineStatus"));
            if ("APPROVED".equals(status) || "REJECTED".equals(status) || "ARBIT".equals(status)) return true;
        }
        return false;
    }

    /** 처리완료(APPROVED/REJECTED/ARBIT) 라인 여부. 결재선 변경에서 미처리(READY/PENDING)와의 구분 기준. */
    private boolean isProcessedLine(Map<String, Object> line) {
        String status = valueOf(line.get("lineStatus"));
        return "APPROVED".equals(status) || "REJECTED".equals(status) || "ARBIT".equals(status);
    }

    /** fromIdx 이후 첫 미승인 구속(APPR/AGREE) 라인 인덱스. 없으면 lineList.size(). */
    private int firstBindingIndex(List<Map<String, Object>> lineList, int fromIdx) {
        for (int i = Math.max(0, fromIdx); i < lineList.size(); i++) {
            Map<String, Object> line = lineList.get(i);
            if ("Y".equals(line.get("sourceApproved"))) continue;
            String t = lineTypeOf(line);
            if ("APPR".equals(t) || "AGREE".equals(t)) return i;
        }
        return lineList.size();
    }

    /** fromIdx 이후 첫 미승인 후결(POST) 라인 인덱스. 없으면 lineList.size(). */
    private int firstPostIndex(List<Map<String, Object>> lineList, int fromIdx) {
        for (int i = Math.max(0, fromIdx); i < lineList.size(); i++) {
            Map<String, Object> line = lineList.get(i);
            if ("Y".equals(line.get("sourceApproved"))) continue;
            if ("POST".equals(lineTypeOf(line))) return i;
        }
        return lineList.size();
    }

    /**
     * 순번이 도래한 READY 협조(COOP) 라인만 PENDING으로 개방한다.
     * - 앞선 순번에 미완료 구속 라인(APPR/AGREE: READY 또는 PENDING)이 남아 있으면 이후 COOP는 READY를 유지한다.
     * - 선행 구속 결재가 모두 완료(APPROVED/ARBIT/REJECTED)되어 권한이 넘어온 COOP는 비구속으로 열리며 다음 결재와 함께 진행된다.
     */
    private List<Map<String, Object>> openEligibleCoopLines(List<Map<String, Object>> lineList, Map<String, Object> paramMap) {
        if (lineList == null || lineList.isEmpty()) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> ordered = new ArrayList<>(lineList);
        ordered.sort((left, right) -> Integer.compare(
                Integer.parseInt(String.valueOf(left.get("lineSeq"))),
                Integer.parseInt(String.valueOf(right.get("lineSeq")))));

        List<Map<String, Object>> newlyOpenedCoop = new ArrayList<>();
        for (Map<String, Object> line : ordered) {
            String type = lineTypeOf(line);
            String status = valueOf(line.get("lineStatus"));
            if ("APPR".equals(type) || "AGREE".equals(type)) {
                if (!"APPROVED".equals(status) && !"ARBIT".equals(status) && !"REJECTED".equals(status)) {
                    break;
                }
                continue;
            }
            if ("COOP".equals(type) && "READY".equals(status)) {
                Map<String, Object> updateParam = new HashMap<>(paramMap);
                updateParam.put("nextLineSeq", line.get("lineSeq"));
                am11Mapper.updateNextLinePending(updateParam);
                line.put("lineStatus", "PENDING");
                newlyOpenedCoop.add(line);
            }
        }
        return newlyOpenedCoop;
    }

    /**
     * openStepAt: 단계 오픈 헬퍼
     * - APPR/AGREE 라인이면 런(헤드 + 뒤따르는 연속 AGREE들) 전체의 READY를 PENDING으로
     * - 그 외(POST 등)이면 단건 headSeq만 PENDING으로
     * - 추가로 선행 구속 결재가 끝난(권한이 도래한) READY COOP를 함께 PENDING으로 개방
     * 실제로 PENDING 설정한 라인들 반환 (알림 루프용)
     */
    private List<Map<String, Object>> openStepAt(String docId, int headSeq, List<Map<String, Object>> lineList, Map<String, Object> paramMap) {
        Map<String, Object> headLine = null;
        for (Map<String, Object> line : lineList) {
            int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
            if (seq == headSeq) {
                headLine = line;
                break;
            }
        }
        if (headLine == null) {
            return Collections.emptyList();
        }

        String headType = lineTypeOf(headLine);

        if ("APPR".equals(headType) || "AGREE".equals(headType)) {
            // 단계 = [headLine] + 뒤따르는 연속 AGREE 라인들
            List<Map<String, Object>> step = new ArrayList<>();
            step.add(headLine);

            // headSeq 다음부터 연속 AGREE 탐색 (중간 COOP/REF는 단계 경계를 끊지 않고 건너뜀)
            for (Map<String, Object> line : lineList) {
                int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
                String type = lineTypeOf(line);

                if (seq > headSeq) {
                    if ("AGREE".equals(type)) {
                        step.add(line);
                    } else if (!isNonBindingStepSkipType(type)) {
                        break;  // APPR/POST 등 비-AGREE 구속/후결 라인: 단계 종료
                    }
                }
            }

            // step의 READY 라인들을 PENDING으로 변경, 메모리 동기화
            for (Map<String, Object> line : step) {
                String status = (String) line.get("lineStatus");
                if ("READY".equals(status)) {
                    Map<String, Object> updateParam = new HashMap<>(paramMap);
                    updateParam.put("nextLineSeq", line.get("lineSeq"));
                    am11Mapper.updateNextLinePending(updateParam);
                    line.put("lineStatus", "PENDING");
                }
            }

            // 선행 구속 결재가 모두 끝난 순번 도래 COOP만 개방
            List<Map<String, Object>> newlyOpenedCoop = openEligibleCoopLines(lineList, paramMap);

            // 반환: 구속 단계(결재+합의)를 앞에, 새로 열린 협조를 뒤에 둔다.
            // 호출부의 openedLines.get(0)(이벤트 기준 라인)이 협조로 바뀌지 않도록 순서 유지.
            List<Map<String, Object>> opened = new ArrayList<>(step);
            opened.addAll(newlyOpenedCoop);
            return opened;
        } else {
            // 단건: headSeq 라인만 PENDING으로 (POST, COOP, 기타) + 순번 도래 COOP 개방
            if ("READY".equals(valueOf(headLine.get("lineStatus")))) {
                Map<String, Object> updateParam = new HashMap<>(paramMap);
                updateParam.put("nextLineSeq", headSeq);
                am11Mapper.updateNextLinePending(updateParam);
                headLine.put("lineStatus", "PENDING");
            }
            List<Map<String, Object>> opened = new ArrayList<>();
            opened.add(headLine);
            for (Map<String, Object> coop : openEligibleCoopLines(lineList, paramMap)) {
                if (!String.valueOf(headSeq).equals(String.valueOf(coop.get("lineSeq")))) {
                    opened.add(coop);
                }
            }
            return opened;
        }
    }

    @Override
    public Map<String, Object> cancelApproval(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        String docId = (String) paramMap.get("docId");
        String userId = (String) paramMap.get("userId");

        Map<String, Object> docLock = am11Mapper.selectApprovalDocForUpdate(paramMap);
        if (docLock == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "대상 문서를 찾을 수 없습니다.");
            return resultMap;
        }

        // 기안자 본인 확인
        String draUserId = (String) docLock.get("draUserId");
        if (!userId.equals(draUserId)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "기안자 본인만 상신 취소(회수)할 수 있습니다.");
            return resultMap;
        }

        // 문서 상태 확인: 아직 아무도 결재하지 않은 상신 상태(REQUEST)에서만 회수할 수 있다.
        // (완료/반려/기취소 문서는 currLineSeq가 1에 남아 순번 검사만으로는 걸러지지 않는다)
        String cancelDocStatus = valueOf(docLock.get("docStatus"));
        if (!"REQUEST".equals(cancelDocStatus)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "상신 상태의 문서만 취소(회수)할 수 있습니다. (현재 상태: " + cancelDocStatus + ")");
            return resultMap;
        }

        // 구속 결재 처리 이력 확인 (커서 위치가 아닌 승인 이력으로 판정)
        if (hasBindingApprovalHistory(am11Mapper.selectApprovalLineList(paramMap))) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "이미 결재가 진행된 문서는 상신 취소할 수 없습니다.");
            return resultMap;
        }

        Map<String, Object> docStatusParam = new HashMap<>(paramMap);
        docStatusParam.put("nextStatus", "CANCELLED");
        docStatusParam.put("currLineSeq", 0);
        docStatusParam.put("currApproverId", "");
        docStatusParam.put("currApproverNm", "");
        am11Mapper.updateApprovalDocStatus(docStatusParam);

        // 이력 기록
        paramMap.put("actType", "CANCEL");
        paramMap.put("prevStatus", docLock.get("docStatus"));
        paramMap.put("nextStatus", "CANCELLED");
        paramMap.put("actOpinion", "기안자 상신 취소");
        am11Mapper.insertApprovalHist(paramMap);
        writeAudit(paramMap, docLock, "CANCEL", "기안자 상신 취소(회수)");

        // ERP 사후처리 및 이벤트
        Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(paramMap);
        String erpBizType = (docInfo != null) ? (String) docInfo.get("erpBizType") : null;
        postProcessorRegistry.processCancelled(erpBizType, docInfo, paramMap);

        // 현재 결재자 취소 알림 큐 적재
        try {
            String currApproverId = (String) docLock.get("currApproverId");
            if (currApproverId != null && !currApproverId.trim().isEmpty()) {
                Map<String, Object> notifParam = new HashMap<>();
                notifParam.put("docId", docId);
                notifParam.put("eventType", "CANCEL");
                notifParam.put("receiverId", currApproverId);
                notifParam.put("receiverNm", (String) docLock.get("currApproverNm"));
                notifParam.put("notifChannel", "KAKAO");
                notifParam.put("notifTitle", "[" + docLock.get("docNo") + "] 결재 문서가 회수되었습니다");
                notifParam.put("notifMsg", "기안자(" + docLock.get("draUserNm") + ")가 상신 문서를 회수(취소)하였습니다.");
                enqueueApprovalNotification(notifParam, paramMap);
            }
        } catch (Exception ne) {
            logger.warn("취소 알림 큐 적재 경고: docId={}", docId, ne);
        }

        copyApprovalTodoIdentity(paramMap, docInfo != null ? docInfo : docLock);
        String cancelReceiverId = docLock.get("currApproverId") != null ? String.valueOf(docLock.get("currApproverId")) : "";
        String cancelReceiverNm = docLock.get("currApproverNm") != null ? String.valueOf(docLock.get("currApproverNm")) : "";
        String cancelDraUserNm = docLock.get("draUserNm") != null ? String.valueOf(docLock.get("draUserNm"))
                : (docInfo != null && docInfo.get("draUserNm") != null ? String.valueOf(docInfo.get("draUserNm")) : "");
        eventPublisher.publishEvent(new ApprovalEvent(
            "CANCEL", docId, (String) docLock.get("docNo"), docInfo != null ? (String) docInfo.get("docTitle") : "",
            draUserId, cancelDraUserNm, cancelReceiverId, cancelReceiverNm, paramMap
        ));

        // SSE 카운트 갱신 트리거 (회수 시 기존 대기결재자 및 기안자 건수 갱신)
        if (sseNotificationService != null) {
            try {
                String coCd = String.valueOf(paramMap.get("coCd") != null ? paramMap.get("coCd") : "GUN");
                String currApproverId = (String) docLock.get("currApproverId");
                sseNotificationService.triggerCountUpdate(coCd, draUserId, currApproverId);
            } catch (Exception sseEx) {
                logger.warn("AM 회수 후 SSE 카운트 갱신 실패: docId={}", docId, sseEx);
            }
        }

        resultMap.put("docId", docId);
        resultMap.put("resultCode", "200");
        resultMap.put("resultMessage", "상신이 취소(회수)되었습니다.");
        return resultMap;
    }

    @Override
    public Map<String, Object> cancelArbitDocument(Map<String, Object> paramMap) {
        Map<String, Object> result = new HashMap<>();
        String userId = valueOf(paramMap.get("userId"));
        Map<String, Object> doc = am11Mapper.selectApprovalDocForUpdate(paramMap);
        if (doc == null) throw new IllegalStateException("결재문서를 찾을 수 없습니다.");
        Map<String, Object> arbitLine = am11Mapper.selectArbitLineForCancel(paramMap);
        if (arbitLine == null) {
            result.put("docId", paramMap.get("docId"));
            result.put("resultCode", "200");
            result.put("resultMessage", "이미 전결 취소되었거나 취소할 전결 행이 없습니다.");
            return result;
        }
        int lineSeq = Integer.parseInt(String.valueOf(arbitLine.get("lineSeq")));
        paramMap.put("lineSeq", lineSeq);
        paramMap.put("pgmId", "AM1201P01");

        // Final Pre-Check: 전결 순번 이후 결재자가 이미 승인/반려 처리한 경우 전결 취소 불가
        List<Map<String, Object>> currentLines = am11Mapper.selectApprovalLineList(paramMap);
        if (currentLines != null) {
            for (Map<String, Object> line : currentLines) {
                if (line == null || line.get("lineSeq") == null) continue;
                int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
                if (seq <= lineSeq) continue;
                String lType = lineTypeOf(line);
                if ("COOP".equals(lType) || "REF".equals(lType) || "REFERENCE".equals(lType) || "NOTIFY".equals(lType)) {
                    continue;
                }
                String lStatus = valueOf(line.get("lineStatus"));
                if ("APPROVED".equals(lStatus) || "REJECTED".equals(lStatus)) {
                    throw new IllegalStateException("이후 결재자가 이미 결재 처리하여 전결을 취소할 수 없습니다.");
                }
            }
        }

        if (valueOf(paramMap.get("userNm")).isEmpty()
                || valueOf(paramMap.get("deptNm")).isEmpty()
                || valueOf(paramMap.get("levelNm")).isEmpty()) {
            throw new IllegalStateException("전결 취소 이력의 처리자 Snapshot 정보가 없어 전체 처리를 롤백했습니다.");
        }

        int current = am11Mapper.cancelArbitCurrentLine(paramMap);
        if (current != 1) throw new IllegalStateException("전결 처리자 본인만 전결을 취소할 수 있습니다.");
        am11Mapper.resetArbitRemainingLines(paramMap);

        Map<String, Object> info = am11Mapper.selectApprovalDocInfo(paramMap);
        String erpKey = valueOf(info == null ? null : info.get("erpBizKey"));
        String wb20Div2CodeId = valueOf(arbitLine.get("wb20Div2CodeId"));
        Object wb20SanctnSnObj = arbitLine.get("wb20SanctnSn");
        if (!erpKey.isEmpty()) {
            Map<String, Object> wb = new HashMap<>(paramMap);
            wb.put("coCd", valueOf(doc.get("coCd")));
            wb.put("erpBizKey", erpKey);
            wb.put("todoDiv2CodeId", wb20Div2CodeId);
            wb.put("wb20SanctnSn", wb20SanctnSnObj != null ? wb20SanctnSnObj : lineSeq);
            am11Mapper.resetWb20ArbitRemainingLines(wb);

            // 출장신청서(TODODIV2190) / 출장복명서(TODODIV2200) 신청부서 전결 취소 시 결재상태를 진행중(APRVSTS02)으로 복구
            if ("TODODIV2190".equals(wb20Div2CodeId)) {
                Map<String, Object> pm51StsParam = new HashMap<>();
                pm51StsParam.put("tripReqNo", erpKey);
                pm51StsParam.put("aprvStsCd", "APRVSTS02");
                pm51StsParam.put("userId", userId);
                am11Mapper.updatePm51TripReqAprvSts(pm51StsParam);
            } else if ("TODODIV2200".equals(wb20Div2CodeId)) {
                Map<String, Object> pm52StsParam = new HashMap<>();
                pm52StsParam.put("tripRptNo", erpKey);
                pm52StsParam.put("aprvStsCd", "APRVSTS02");
                pm52StsParam.put("userId", userId);
                am11Mapper.updatePm52TripRptAprvSts(pm52StsParam);
            }
        }

        Map<String, Object> status = new HashMap<>(paramMap);
        status.put("nextStatus", "PROGRESS");
        status.put("currApproverId", arbitLine.get("approverId"));
        status.put("currApproverNm", arbitLine.get("approverNm"));
        status.put("currLineSeq", lineSeq);
        am11Mapper.updateApprovalDocStatus(status);

        paramMap.put("actType", "ARBIT_CANCEL");
        paramMap.put("prevStatus", doc.get("docStatus"));
        paramMap.put("nextStatus", "PROGRESS");
        paramMap.put("actOpinion", "전결 취소");
        am11Mapper.insertApprovalHist(paramMap);
        writeAudit(paramMap, doc, "ARBIT_CANCEL", "전결 취소");
        result.put("docId", paramMap.get("docId"));
        result.put("resultCode", "200");
        result.put("resultMessage", "전결이 취소되고 이후 결재선이 대기 상태로 복구되었습니다.");
        return result;
    }

    @Override
    public Map<String, Object> arbitDocument(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        String docId = (String) paramMap.get("docId");
        String userId = (String) paramMap.get("userId");
        String apprOpinion = (String) paramMap.get("apprOpinion");
        if (paramMap.get("pgmId") == null || String.valueOf(paramMap.get("pgmId")).trim().isEmpty()) {
            paramMap.put("pgmId", "AM11_ARBIT");
        }

        Map<String, Object> docLock = am11Mapper.selectApprovalDocForUpdate(paramMap);
        if (docLock == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "결재 대상 문서를 찾을 수 없습니다.");
            return resultMap;
        }

        reconcileCompletedDocStatusIfNeeded(paramMap, docLock);
        String docStatus = (String) docLock.get("docStatus");
        if (!"REQUEST".equals(docStatus) && !"PROGRESS".equals(docStatus)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "진행 중인 문서만 전결 처리할 수 있습니다.");
            return resultMap;
        }
        if (!isCurrentApprovalActor(paramMap, docLock)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 결재자 또는 대결자만 전결 처리할 수 있습니다.");
            return resultMap;
        }

        // 2. 결재선 목록 조회 및 현재 전결자(acting line) 식별
        List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(paramMap);
        Map<String, Object> actingLine = null;

        // 1차: 직접 소유
        for (Map<String, Object> line : lineList) {
            String status = (String) line.get("lineStatus");
            if ("PENDING".equals(status)) {
                String approverId = (String) line.get("approverId");
                if (userId.equals(approverId)) {
                    actingLine = line;
                    break;
                }
            }
        }

        // 2차: 대결(위임) 소유
        if (actingLine == null) {
            for (Map<String, Object> line : lineList) {
                String status = (String) line.get("lineStatus");
                if ("PENDING".equals(status)) {
                    String approverId = (String) line.get("approverId");
                    Map<String, Object> delegParam = new HashMap<>();
                    delegParam.put("originUserId", approverId);
                    delegParam.put("delegateUserId", userId);
                    Map<String, Object> activeDeleg = am11Mapper.selectActiveDelegation(delegParam);
                    if (activeDeleg != null) {
                        actingLine = line;
                        break;
                    }
                }
            }
        }

        if (actingLine == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 전결자 정보를 찾을 수 없습니다.");
            return resultMap;
        }

        int actingSeq = Integer.parseInt(String.valueOf(actingLine.get("lineSeq")));
        String actingType = lineTypeOf(actingLine);

        // lineType 검증: APPR/POST만 전결 가능 (협조/합의자 권한상승 방지)
        if (!("APPR".equals(actingType) || "POST".equals(actingType))) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "전결 권한이 없습니다. (현재 역할: " + actingType + ")");
            return resultMap;
        }

        // WB24/QM01 업무별 승인 추가값 검증·수집 (전결도 평가팀장 투입공수 필수 검증 동일 적용)
        Map<String, String> bizApprovalExtra;
        try {
            bizApprovalExtra = buildBizApprovalExtra(docLock, actingLine, userId, paramMap);
        } catch (IllegalArgumentException e) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", e.getMessage());
            return resultMap;
        }

        // 1. 현재 결재선 전결 승인 처리
        Map<String, Object> updateLineParam = new HashMap<>(paramMap);
        updateLineParam.put("lineSeq", actingSeq);
        updateLineParam.put("lineStatus", "APPROVED");
        updateLineParam.put("arbitYn", "Y");
        updateLineParam.put("apprOpinion", apprOpinion != null ? apprOpinion : "전결 승인");
        am11Mapper.updateApprovalLineStatus(updateLineParam);

        // WB20 원본문서는 현재 전결자 행만 기존 승인 서비스로 처리한다.
        // 전체 TODO_NO를 일괄 갱신하면 이미 승인된 이전 행의 승인시각이 훼손된다.
        Map<String, Object> linkedDocInfo = am11Mapper.selectApprovalDocInfo(paramMap);
        boolean linkedWb20 = linkedDocInfo != null
                && linkedDocInfo.get("erpBizKey") != null
                && !String.valueOf(linkedDocInfo.get("erpBizKey")).trim().isEmpty();
        if (linkedWb20) {
            String approverId = (String) actingLine.get("approverId");
            executeLinkedWb20Approval(docLock, actingLine, approverId,
                    actingSeq,
                    userId, apprOpinion != null ? apprOpinion : "전결 승인", bizApprovalExtra);
        }

        String currentDiv2CodeId = (actingLine != null && actingLine.get("wb20Div2CodeId") != null)
                ? String.valueOf(actingLine.get("wb20Div2CodeId")).trim() : "";

        // PM51 출장신청서(TODODIV2190: 신청부서 / TODODIV2191: 관리부서), 출장복명서(TODODIV2200: 신청부서 / TODODIV2201: 관리부서)
        boolean isStage1 = "TODODIV2190".equals(currentDiv2CodeId) || "TODODIV2200".equals(currentDiv2CodeId);
        boolean isStage2 = "TODODIV2191".equals(currentDiv2CodeId) || "TODODIV2201".equals(currentDiv2CodeId);
        boolean isTwoStageDiv2 = isStage1 || isStage2;

        if (isTwoStageDiv2) {
            // 3. 해당 결재구분(TODO_DIV2_CODE_ID) 내의 잔여 결재라인만 전결 종결 처리
            Map<String, Object> arbitDiv2Param = new HashMap<>(updateLineParam);
            arbitDiv2Param.put("wb20Div2CodeId", currentDiv2CodeId);
            am11Mapper.updateRemainingLinesArbitByDiv2(arbitDiv2Param);

            // ERP(TB_WB20M03)에서도 해당 결재구분 내 잔여 결재선 일괄 완료 처리
            if (linkedWb20) {
                Map<String, Object> wb20ArbitParam = new HashMap<>(paramMap);
                wb20ArbitParam.put("erpBizKey", linkedDocInfo.get("erpBizKey"));
                wb20ArbitParam.put("todoDiv2CodeId", currentDiv2CodeId);
                wb20ArbitParam.put("wb20SanctnSn", actingLine != null ? actingLine.get("wb20SanctnSn") : null);
                wb20ArbitParam.put("apprOpinion", apprOpinion != null ? apprOpinion : "상위 결재자 전결로 인한 종결");
                am11Mapper.updateWb20RemainingLinesArbit(wb20ArbitParam);

                // 출장신청서(TODODIV2190) 신청부서 전결 완료 시 상태를 APRVSTS03(신청부서 결재완료)으로 갱신
                if ("TODODIV2190".equals(currentDiv2CodeId)) {
                    Map<String, Object> pm51StsParam = new HashMap<>();
                    pm51StsParam.put("tripReqNo", linkedDocInfo.get("erpBizKey"));
                    pm51StsParam.put("aprvStsCd", "APRVSTS03");
                    pm51StsParam.put("userId", userId);
                    am11Mapper.updatePm51TripReqAprvSts(pm51StsParam);
                }

                // 출장복명서(TODODIV2200) 신청부서 전결 완료 시에도 동일하게 APRVSTS03으로 갱신
                if ("TODODIV2200".equals(currentDiv2CodeId)) {
                    Map<String, Object> pm52StsParam = new HashMap<>();
                    pm52StsParam.put("tripRptNo", linkedDocInfo.get("erpBizKey"));
                    pm52StsParam.put("aprvStsCd", "APRVSTS03");
                    pm52StsParam.put("userId", userId);
                    am11Mapper.updatePm52TripRptAprvSts(pm52StsParam);
                }
            }
        } else {
            // 3. 일반 단일 단계 결재문서: 이후 결재선 일괄 종결(ARBIT - 후결(POST) 제외)
            am11Mapper.updateRemainingLinesArbit(updateLineParam);

            // ERP(TB_WB20M03)에서도 잔여 결재선 일괄 완료 처리
            if (linkedWb20) {
                Map<String, Object> wb20ArbitParam = new HashMap<>(paramMap);
                wb20ArbitParam.put("erpBizKey", linkedDocInfo.get("erpBizKey"));
                wb20ArbitParam.put("todoDiv2CodeId", currentDiv2CodeId);
                wb20ArbitParam.put("wb20SanctnSn", actingLine != null ? actingLine.get("wb20SanctnSn") : null);
                wb20ArbitParam.put("apprOpinion", apprOpinion != null ? apprOpinion : "상위 결재자 전결로 인한 종결");
                if ("PM08".equals(docLock.get("erpBizType"))) {
                    wb20ArbitParam.put("excludePost", true);
                }
                am11Mapper.updateWb20RemainingLinesArbit(wb20ArbitParam);

                if ("TODODIV2020".equals(currentDiv2CodeId)
                        || "TODODIV2030".equals(currentDiv2CodeId)
                        || "TODODIV2090".equals(currentDiv2CodeId)) {
                    Map<String, String> completeParam = new HashMap<>();
                    completeParam.put("todoNo", String.valueOf(linkedDocInfo.get("erpBizKey")));
                    completeParam.put("userId", userId);
                    completeParam.put("pgmId", "AM1201M01");
                    wb20Svc.completeLinkedBizStatusOnFinalApproval(currentDiv2CodeId, completeParam);
                }
            }
        }

        // 4. 다음 결재자 탐색 (1단계 신청부서 전결 시 2단계 관리부서 결재선 탐색) - 전결 반영 후 최신 결재선 재조회
        lineList = am11Mapper.selectApprovalLineList(paramMap);
        Map<String, Object> nextLine = null;
        if (isStage1 && lineList != null) {
            for (Map<String, Object> line : lineList) {
                int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
                String lType = lineTypeOf(line);
                String lStatus = (String) line.get("lineStatus");
                String lineDiv2 = line.get("wb20Div2CodeId") != null ? String.valueOf(line.get("wb20Div2CodeId")).trim() : "";
                if (seq > actingSeq && ("APPR".equals(lType) || "AGREE".equals(lType))
                        && !currentDiv2CodeId.equals(lineDiv2)
                        && ("READY".equals(lStatus) || "PENDING".equals(lStatus))) {
                    nextLine = line;
                    break;
                }
            }
        }

        // 잔여 후결(POST) 결재선 존재 여부 확인 (다음 일반 결재선이 없을 때만)
        Map<String, Object> nextPostLine = null;
        if (nextLine == null && lineList != null) {
            for (Map<String, Object> line : lineList) {
                int seq = Integer.parseInt(String.valueOf(line.get("lineSeq")));
                String lType = lineTypeOf(line);
                String lStatus = (String) line.get("lineStatus");
                if (seq > actingSeq && "POST".equals(lType) && ("READY".equals(lStatus) || "PENDING".equals(lStatus))) {
                    nextPostLine = line;
                    break;
                }
            }
        }

        String nextDocStatus;
        List<Map<String, Object>> arbitOpenedLines = Collections.emptyList();
        if (nextLine != null) {
            // 2단계(관리부서) 결재선 PENDING 상태로 전환
            nextDocStatus = "PROGRESS";
            int nextSeq = Integer.parseInt(String.valueOf(nextLine.get("lineSeq")));
            arbitOpenedLines = openStepAt(docId, nextSeq, lineList, paramMap);

            Map<String, Object> docStatusParam = new HashMap<>(paramMap);
            docStatusParam.put("nextStatus", nextDocStatus);
            docStatusParam.put("currLineSeq", nextSeq);
            docStatusParam.put("currApproverId", nextLine.get("approverId"));
            docStatusParam.put("currApproverNm", nextLine.get("approverNm"));
            am11Mapper.updateApprovalDocStatus(docStatusParam);
        } else if (nextPostLine != null) {
            // 잔여 후결자가 존재하므로 POST_PROGRESS 상태로 전환
            nextDocStatus = "POST_PROGRESS";
            int postSeq = Integer.parseInt(String.valueOf(nextPostLine.get("lineSeq")));
            arbitOpenedLines = openStepAt(docId, postSeq, lineList, paramMap);

            Map<String, Object> docStatusParam = new HashMap<>(paramMap);
            docStatusParam.put("nextStatus", nextDocStatus);
            docStatusParam.put("currLineSeq", postSeq);
            docStatusParam.put("currApproverId", nextPostLine.get("approverId"));
            docStatusParam.put("currApproverNm", nextPostLine.get("approverNm"));
            am11Mapper.updateApprovalDocStatus(docStatusParam);
        } else {
            // 후결자가 없으면 최종 종결 COMPLETED
            nextDocStatus = "COMPLETED";
            Map<String, Object> docStatusParam = new HashMap<>(paramMap);
            docStatusParam.put("nextStatus", nextDocStatus);
            docStatusParam.put("currLineSeq", actingSeq);
            docStatusParam.put("currApproverId", "");
            docStatusParam.put("currApproverNm", "");
            am11Mapper.updateApprovalDocStatus(docStatusParam);
        }

        // 5. 이력 기록
        paramMap.put("actType", "ARBIT");
        paramMap.put("prevStatus", docLock.get("docStatus"));
        paramMap.put("nextStatus", nextDocStatus);
        paramMap.put("actOpinion", apprOpinion != null ? apprOpinion : (isStage1 ? "신청부서 전결 처리 완료" : "전결 처리 완료"));
        am11Mapper.insertApprovalHist(paramMap);
        writeAudit(paramMap, docLock, "ARBIT", "전결 처리: " + (apprOpinion != null ? apprOpinion : "전결 승인"));

        Map<String, Object> docInfo = linkedDocInfo != null ? linkedDocInfo
                : am11Mapper.selectApprovalDocInfo(paramMap);
        copyApprovalNotificationMetadata(paramMap, docLock, docInfo, currentDiv2CodeId);

        // 6. ERP 사후처리 (최종 COMPLETED 완료 시점에만 트리거)
        if (nextLine == null) {
            String erpBizType = (docInfo != null) ? (String) docInfo.get("erpBizType") : null;
            try {
                paramMap.put("linkedWb20", linkedWb20);
                postProcessorRegistry.processCompleted(erpBizType, docInfo, paramMap);
            } catch (Exception e) {
                logger.error("ERP 사후 연동 실패 (보상 큐 Enqueue): docId={}, erpBizType={}", docId, erpBizType, e);
                try {
                    String payloadJson = objectMapper.writeValueAsString(docInfo);
                    Map<String, Object> compParam = new HashMap<>(paramMap);
                    compParam.put("docId", docId);
                    compParam.put("erpBizType", erpBizType);
                    compParam.put("erpBizKey", docInfo != null ? (String) docInfo.get("erpBizKey") : "");
                    compParam.put("execType", "ARBIT_COMPLETE");
                    compParam.put("payloadJson", payloadJson);
                    compParam.put("errMsg", e.getMessage());
                    approvalQueueSvc.enqueueErpCompensation(compParam);
                } catch (Exception ce) {
                    logger.error("ERP 보상 큐 등록 실패 (원자적 롤백 트리거): docId={}", docId, ce);
                    throw new RuntimeException("전결 ERP 보상 큐 등록 실패로 인해 전체 처리가 롤백되었습니다: " + ce.getMessage(), ce);
                }
            }
        }

        // 7. 알림 큐 적재 및 이벤트 발행
        if (nextLine != null) {
            try {
                Map<String, Object> notifParam = new HashMap<>();
                notifParam.put("docId", docId);
                notifParam.put("eventType", "ARBIT");
                notifParam.put("receiverId", docLock.get("draUserId"));
                notifParam.put("receiverNm", docInfo != null ? docInfo.get("draUserNm") : "");
                notifParam.put("notifChannel", "KAKAO");
                notifParam.put("notifTitle", "[" + docLock.get("docNo") + "] 전결 처리");
                notifParam.put("notifMsg", "전결 처리되었습니다. 결재의견: " + (apprOpinion != null ? apprOpinion : "전결 승인"));
                enqueueApprovalNotification(notifParam, paramMap);
            } catch (Exception ne) {
                logger.warn("다음 단계 결재자 알림 큐 적재 경고: docId={}", docId, ne);
            }

            // 전결 후 다음 단계의 병렬 합의(AGREE) 및 순번 도래 협조(COOP) 대상자에게도 알림 발송
            try {
                Object primaryId = nextLine.get("approverId");
                for (Map<String, Object> openedLine : arbitOpenedLines) {
                    String lType = lineTypeOf(openedLine);
                    String aId = valueOf(openedLine.get("approverId"));
                    if (aId.isEmpty()) continue;
                    boolean isCoopLine = "COOP".equals(lType);
                    if (!isCoopLine && primaryId != null && String.valueOf(primaryId).equals(aId)) continue;
                    if (!isCoopLine && !"APPR".equals(lType) && !"AGREE".equals(lType)) continue;
                    Map<String, Object> lineSource = new HashMap<>(paramMap);
                    if (openedLine.get("wb20TodoNo") != null) lineSource.put("wb20TodoNo", openedLine.get("wb20TodoNo"));
                    if (openedLine.get("wb20Div2CodeId") != null) lineSource.put("todoDiv2CodeId", openedLine.get("wb20Div2CodeId"));
                    Map<String, Object> extraNotif = new HashMap<>();
                    extraNotif.put("docId", docId);
                    extraNotif.put("eventType", "APPROVE_NEXT");
                    extraNotif.put("receiverId", aId);
                    extraNotif.put("receiverNm", openedLine.get("approverNm"));
                    extraNotif.put("notifChannel", "KAKAO");
                    extraNotif.put("notifTitle", isCoopLine
                            ? "[" + docLock.get("docNo") + "] 협조 요청 문서가 도착했습니다"
                            : "[" + docLock.get("docNo") + "] 결재 대기 문서가 도착했습니다");
                    extraNotif.put("notifMsg", isCoopLine
                            ? "협조(의견) 요청이 도착했습니다. 문서를 확인하여 협조 의견을 등록해 주십시오."
                            : "결재 순번이 도래하였습니다. 문서를 확인하십시오.");
                    enqueueApprovalNotification(extraNotif, lineSource);
                }
            } catch (Exception ne) {
                logger.warn("전결 후 병렬/협조 알림 큐 적재 경고: docId={}", docId, ne);
            }

            eventPublisher.publishEvent(new ApprovalEvent(
                "ARBIT", docId, (String) docLock.get("docNo"), "전결 처리",
                (String) docLock.get("draUserId"), docInfo != null ? (String) docInfo.get("draUserNm") : "",
                (String) nextLine.get("approverId"), (String) nextLine.get("approverNm"), paramMap
            ));
        } else if (nextPostLine != null) {
            try {
                Map<String, Object> notifParam = new HashMap<>();
                notifParam.put("docId", docId);
                notifParam.put("eventType", "ARBIT");
                notifParam.put("receiverId", docLock.get("draUserId"));
                notifParam.put("receiverNm", docInfo != null ? docInfo.get("draUserNm") : "");
                notifParam.put("notifChannel", "KAKAO");
                notifParam.put("notifTitle", "[" + docLock.get("docNo") + "] 전결 처리");
                notifParam.put("notifMsg", "전결 처리되었습니다. 결재의견: " + (apprOpinion != null ? apprOpinion : "전결 승인"));
                enqueueApprovalNotification(notifParam, paramMap);
            } catch (Exception ne) {
                logger.warn("전결 후 후결 알림 큐 적재 경고: docId={}", docId, ne);
            }

            eventPublisher.publishEvent(new ApprovalEvent(
                "ARBIT", docId, (String) docLock.get("docNo"), "전결 처리",
                (String) docLock.get("draUserId"), docInfo != null ? (String) docInfo.get("draUserNm") : "",
                (String) nextPostLine.get("approverId"), (String) nextPostLine.get("approverNm"), paramMap
            ));
        } else {
            try {
                Map<String, Object> notifParam = new HashMap<>();
                notifParam.put("docId", docId);
                notifParam.put("eventType", "COMPLETE");
                notifParam.put("receiverId", docLock.get("draUserId"));
                notifParam.put("receiverNm", docInfo != null ? docInfo.get("draUserNm") : "");
                notifParam.put("notifChannel", "KAKAO");
                notifParam.put("notifTitle", "[" + docLock.get("docNo") + "] 전결로 최종 승인 완료되었습니다");
                notifParam.put("notifMsg", "상신하신 문서가 전결로 최종 승인 완료되었습니다: " + (docInfo != null ? docInfo.get("docTitle") : ""));
                enqueueApprovalNotification(notifParam, paramMap);
            } catch (Exception ne) {
                logger.warn("전결 완료 알림 큐 적재 경고: docId={}", docId, ne);
            }

            eventPublisher.publishEvent(new ApprovalEvent(
                "COMPLETE", docId, (String) docLock.get("docNo"), docInfo != null ? (String) docInfo.get("docTitle") : "",
                (String) docLock.get("draUserId"), docInfo != null ? (String) docInfo.get("draUserNm") : "", "", "", paramMap
            ));
        }

        String resultMsg;
        if (nextLine != null) {
            resultMsg = "전결 처리되었습니다. 관리부서 결재 단계로 전환되었습니다.";
        } else if (nextPostLine != null) {
            resultMsg = "전결 처리되었습니다. 사후결재(후결) 단계로 전환되었습니다.";
        } else {
            resultMsg = nextPostLine != null ? "전결 처리되었습니다. 사후결재(후결) 단계로 전환되었습니다." : "전결 처리되어 최종 승인 종결되었습니다.";
        }

        resultMap.put("docId", docId);
        resultMap.put("nextStatus", nextDocStatus);
        resultMap.put("resultCode", "200");
        resultMap.put("resultMessage", resultMsg);
        return resultMap;
    }

    private boolean isCurrentApprovalActor(Map<String, Object> paramMap, Map<String, Object> docLock) {
        String userId = (String) paramMap.get("userId");
        if (userId == null) return false;
        Map<String, Object> lineParam = new HashMap<>(paramMap);
        lineParam.put("docId", docLock.get("docId"));
        List<Map<String, Object>> lines = am11Mapper.selectApprovalLineList(lineParam);
        // PENDING 라인 중에서 현재 사용자(또는 대결자)가 있으면 결재 가능
        for (Map<String, Object> line : lines) {
            String status = (String) line.get("lineStatus");
            if ("PENDING".equals(status)) {
                String approverId = (String) line.get("approverId");
                if (userId.equals(approverId)) return true;
                Map<String, Object> delegParam = new HashMap<>();
                delegParam.put("originUserId", approverId);
                delegParam.put("delegateUserId", userId);
                if (am11Mapper.selectActiveDelegation(delegParam) != null) return true;
            }
        }
        return false;
    }

    /**
     * CR02에서는 COOP가 결재 순번을 통제하지 않는다. 현재 결재 단계의 APPR/AGREE 행이
     * READY로 남았거나 문서 포인터가 COOP를 가리키는 경우, 실제 현재 결재자 요청에 한해
     * 해당 단계만 PENDING으로 열고 문서 포인터를 정렬한다.
     */
    private void reconcileCr02CurrentApprovalStage(Map<String, Object> paramMap,
            Map<String, Object> docLock, String userId) {
        Map<String, Object> lineParam = new HashMap<>(paramMap);
        lineParam.put("docId", docLock.get("docId"));
        List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(lineParam);
        List<Map<String, Object>> stage = findCr02CurrentApprovalStage(lineList);
        if (stage.isEmpty()) return;

        boolean isStageActor = false;
        for (Map<String, Object> line : stage) {
            String approverId = line.get("approverId") == null ? null : String.valueOf(line.get("approverId"));
            String actualUserId = line.get("actualUserId") == null ? null : String.valueOf(line.get("actualUserId"));
            if (userId != null && (userId.equals(approverId) || userId.equals(actualUserId))) {
                isStageActor = true;
                break;
            }
            if (userId != null && approverId != null) {
                Map<String, Object> delegateParam = new HashMap<>();
                delegateParam.put("originUserId", approverId);
                delegateParam.put("delegateUserId", userId);
                if (am11Mapper.selectActiveDelegation(delegateParam) != null) {
                    isStageActor = true;
                    break;
                }
            }
        }
        if (!isStageActor) return;

        Map<String, Object> stageHead = stage.get(0);
        int stageHeadSeq = Integer.parseInt(String.valueOf(stageHead.get("lineSeq")));
        boolean linePromoted = false;
        for (Map<String, Object> line : stage) {
            if ("READY".equals(String.valueOf(line.get("lineStatus")).trim())) {
                Map<String, Object> updateParam = new HashMap<>(paramMap);
                updateParam.put("docId", docLock.get("docId"));
                updateParam.put("nextLineSeq", line.get("lineSeq"));
                am11Mapper.updateNextLinePending(updateParam);
                line.put("lineStatus", "PENDING");
                linePromoted = true;
            }
        }

        int currentSeq = docLock.get("currLineSeq") == null
                ? 0 : Integer.parseInt(String.valueOf(docLock.get("currLineSeq")));
        String currentApproverId = docLock.get("currApproverId") == null
                ? null : String.valueOf(docLock.get("currApproverId"));
        String stageApproverId = String.valueOf(stageHead.get("approverId"));
        boolean cursorMismatch = currentSeq != stageHeadSeq || !stageApproverId.equals(currentApproverId);
        if (!linePromoted && !cursorMismatch) return;

        Map<String, Object> docUpdateParam = new HashMap<>(paramMap);
        docUpdateParam.put("docId", docLock.get("docId"));
        docUpdateParam.put("nextStatus", docLock.get("docStatus"));
        docUpdateParam.put("currLineSeq", stageHeadSeq);
        docUpdateParam.put("currApproverId", stageHead.get("approverId"));
        docUpdateParam.put("currApproverNm", stageHead.get("approverNm"));
        am11Mapper.updateApprovalDocStatus(docUpdateParam);
        docLock.put("currLineSeq", stageHeadSeq);
        docLock.put("currApproverId", stageHead.get("approverId"));
        docLock.put("currApproverNm", stageHead.get("approverNm"));
    }

    private List<Map<String, Object>> findCr02CurrentApprovalStage(List<Map<String, Object>> lineList) {
        if (lineList == null || lineList.isEmpty()) return Collections.emptyList();

        List<Map<String, Object>> orderedLines = new ArrayList<>(lineList);
        orderedLines.sort((left, right) -> Integer.compare(
                Integer.parseInt(String.valueOf(left.get("lineSeq"))),
                Integer.parseInt(String.valueOf(right.get("lineSeq")))));

        int headIndex = -1;
        for (int i = 0; i < orderedLines.size(); i++) {
            Map<String, Object> line = orderedLines.get(i);
            String type = lineTypeOf(line);
            String status = String.valueOf(line.get("lineStatus")).trim();
            if (("APPR".equals(type) || "AGREE".equals(type))
                    && !"APPROVED".equals(status) && !"REJECTED".equals(status) && !"ARBIT".equals(status)) {
                headIndex = i;
                break;
            }
        }

        if (headIndex < 0) {
            for (int i = 0; i < orderedLines.size(); i++) {
                Map<String, Object> line = orderedLines.get(i);
                String status = String.valueOf(line.get("lineStatus")).trim();
                if ("POST".equals(lineTypeOf(line))
                        && !"APPROVED".equals(status) && !"REJECTED".equals(status) && !"ARBIT".equals(status)) {
                    headIndex = i;
                    break;
                }
            }
        }
        if (headIndex < 0) return Collections.emptyList();

        List<Map<String, Object>> stage = new ArrayList<>();
        Map<String, Object> head = orderedLines.get(headIndex);
        stage.add(head);
        if ("APPR".equals(lineTypeOf(head)) || "AGREE".equals(lineTypeOf(head))) {
            for (int i = headIndex + 1; i < orderedLines.size(); i++) {
                Map<String, Object> line = orderedLines.get(i);
                String t = lineTypeOf(line);
                if (isNonBindingStepSkipType(t)) continue;
                if (!"AGREE".equals(t)) break;
                String status = String.valueOf(line.get("lineStatus")).trim();
                if (!"APPROVED".equals(status) && !"REJECTED".equals(status) && !"ARBIT".equals(status)) {
                    stage.add(line);
                }
            }
        }
        return stage;
    }

    /**
     * 모든 구속/후결 결재선(APPR/AGREE/POST)이 완료되고 반려(REJECTED)가 없는데
     * 마스터 DOC_STATUS만 REQUEST/PROGRESS/POST_PROGRESS로 남아 있는 경우 COMPLETED로 자동 보정한다.
     * 멱등: 보정이 불필요하면 no-op. 실패 시 로그만 남기고 호출 흐름을 막지 않는다.
     */
    private boolean reconcileCompletedDocStatusIfNeeded(Map<String, Object> paramMap, Map<String, Object> docMap) {
        if (docMap == null || docMap.get("docId") == null) {
            return false;
        }
        String docStatus = valueOf(docMap.get("docStatus"));
        if (!"REQUEST".equals(docStatus) && !"PROGRESS".equals(docStatus) && !"POST_PROGRESS".equals(docStatus)) {
            return false;
        }
        try {
            Map<String, Object> lineParam = new HashMap<>(paramMap);
            lineParam.put("docId", docMap.get("docId"));
            List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(lineParam);
            if (!isAllApprovalLinesCompleted(lineList)) {
                return false;
            }

            Map<String, Object> locked = am11Mapper.selectApprovalDocForUpdate(lineParam);
            if (locked == null) {
                return false;
            }
            String lockedStatus = valueOf(locked.get("docStatus"));
            if (!"REQUEST".equals(lockedStatus) && !"PROGRESS".equals(lockedStatus) && !"POST_PROGRESS".equals(lockedStatus)) {
                return false;
            }
            List<Map<String, Object>> lockedLines = am11Mapper.selectApprovalLineList(lineParam);
            if (!isAllApprovalLinesCompleted(lockedLines)) {
                return false;
            }

            int maxSeq = 0;
            for (Map<String, Object> line : lockedLines) {
                Object seqObj = line.get("lineSeq");
                if (seqObj != null) {
                    int seq = Integer.parseInt(String.valueOf(seqObj));
                    if (seq > maxSeq) {
                        maxSeq = seq;
                    }
                }
            }

            Map<String, Object> updateParam = new HashMap<>(lineParam);
            updateParam.put("nextStatus", "COMPLETED");
            updateParam.put("currLineSeq", maxSeq);
            updateParam.put("currApproverId", "");
            updateParam.put("currApproverNm", "");
            if (valueOf(updateParam.get("userId")).isEmpty()) {
                updateParam.put("userId", "SYSTEM");
            }
            if (valueOf(updateParam.get("pgmId")).isEmpty()) {
                updateParam.put("pgmId", "AM11_RECONCILE");
            }
            am11Mapper.updateApprovalDocStatus(updateParam);

            docMap.put("docStatus", "COMPLETED");
            docMap.put("docStatusNm", "완료");
            docMap.put("currLineSeq", maxSeq);
            docMap.put("currApproverId", "");
            docMap.put("currApproverNm", "");
            logger.info("[AM 상태 자동 보정] 모든 결재선 완료 문서 COMPLETED 복구: docId={}, prevStatus={}",
                    docMap.get("docId"), lockedStatus);
            return true;
        } catch (Exception e) {
            logger.warn("[AM 상태 자동 보정] 실패(무시하고 진행): docId={}", docMap.get("docId"), e);
            return false;
        }
    }

    private boolean isAllApprovalLinesCompleted(List<Map<String, Object>> lineList) {
        if (lineList == null || lineList.isEmpty()) {
            return false;
        }
        boolean hasBindingLine = false;
        for (Map<String, Object> line : lineList) {
            String type = lineTypeOf(line);
            String status = valueOf(line.get("lineStatus"));
            if ("REJECTED".equals(status)) {
                return false;
            }
            if ("APPR".equals(type) || "AGREE".equals(type)) {
                hasBindingLine = true;
                if (!"APPROVED".equals(status) && !"ARBIT".equals(status)) {
                    return false;
                }
            } else if ("POST".equals(type)) {
                if ("READY".equals(status) || "PENDING".equals(status)) {
                    return false;
                }
            }
        }
        return hasBindingLine;
    }

    /**
     * 교착된 결재 단계의 헤드 라인을 탐색한다.
     * - 활성 PENDING 구속(APPR/AGREE) 단계 안에 READY로 누락된 병렬 AGREE 멤버가 있으면 그 단계 헤드 반환
     * - PENDING 구속 라인이 없고 첫 미승인 구속 라인이 READY이면 그 라인 반환
     * - 모든 구속(APPR/AGREE) 라인이 완료됐는데 PENDING POST 없이 READY POST(후결)가 남아 있으면 첫 READY POST 반환
     */
    private Map<String, Object> findStuckBindingHead(List<Map<String, Object>> lineList) {
        if (lineList == null || lineList.isEmpty()) return null;

        List<Map<String, Object>> ordered = new ArrayList<>(lineList);
        ordered.sort((left, right) -> Integer.compare(
                Integer.parseInt(String.valueOf(left.get("lineSeq"))),
                Integer.parseInt(String.valueOf(right.get("lineSeq")))));

        for (Map<String, Object> line : ordered) {
            if ("REJECTED".equals(valueOf(line.get("lineStatus")))) {
                return null;
            }
        }

        int firstPendingIdx = -1;
        int firstReadyBindingIdx = -1;
        for (int i = 0; i < ordered.size(); i++) {
            Map<String, Object> line = ordered.get(i);
            String type = lineTypeOf(line);
            if (!"APPR".equals(type) && !"AGREE".equals(type)) continue;
            String status = valueOf(line.get("lineStatus"));
            if ("PENDING".equals(status)) {
                if (firstPendingIdx < 0) firstPendingIdx = i;
            } else if ("READY".equals(status)) {
                if (firstReadyBindingIdx < 0) firstReadyBindingIdx = i;
            }
        }

        if (firstPendingIdx >= 0) {
            int stepStartIdx = firstPendingIdx;
            if ("AGREE".equals(lineTypeOf(ordered.get(firstPendingIdx)))) {
                for (int i = firstPendingIdx - 1; i >= 0; i--) {
                    String type = lineTypeOf(ordered.get(i));
                    if (isNonBindingStepSkipType(type)) continue;
                    if ("APPR".equals(type)) {
                        if ("READY".equals(valueOf(ordered.get(i).get("lineStatus")))) {
                            stepStartIdx = i;
                        }
                        break;
                    }
                    if ("AGREE".equals(type)) {
                        if ("READY".equals(valueOf(ordered.get(i).get("lineStatus")))) {
                            stepStartIdx = i;
                        }
                        continue;
                    }
                    break;
                }
            }
            if ("READY".equals(valueOf(ordered.get(stepStartIdx).get("lineStatus")))) {
                return ordered.get(stepStartIdx);
            }
            for (int i = stepStartIdx + 1; i < ordered.size(); i++) {
                String type = lineTypeOf(ordered.get(i));
                if (isNonBindingStepSkipType(type)) continue;
                if ("AGREE".equals(type)) {
                    if ("READY".equals(valueOf(ordered.get(i).get("lineStatus")))) {
                        return ordered.get(stepStartIdx);
                    }
                } else {
                    break;
                }
            }
            return null;
        }

        if (firstReadyBindingIdx >= 0) {
            return ordered.get(firstReadyBindingIdx);
        }

        Map<String, Object> firstReadyPost = null;
        for (Map<String, Object> line : ordered) {
            if (!"POST".equals(lineTypeOf(line))) continue;
            String status = valueOf(line.get("lineStatus"));
            if ("PENDING".equals(status)) return null;
            if (firstReadyPost == null && "READY".equals(status)) {
                firstReadyPost = line;
            }
        }
        return firstReadyPost;
    }

    /**
     * 비-CR02 문서 보정: PENDING 구속(APPR/AGREE) 라인이 없는데 첫 미승인 구속 라인이 READY로 남아 있으면
     * (커서가 협조/후결 등 비구속 라인에 머문 기존 결함으로 인한 교착) 그 단계를 열고 문서 포인터를 정렬한다.
     * 멱등: 정상 상태(PENDING 구속 존재, 또는 미승인 구속 없음)면 no-op. 실패는 로그 후 무시(조회/승인을 막지 않음).
     * @return 이번 호출에서 READY→PENDING으로 전환된 라인(알림 대상). 변경 없으면 빈 목록.
     */
    private List<Map<String, Object>> reconcileBindingCursor(Map<String, Object> paramMap, Map<String, Object> docLock) {
        // 취소된 WB20(N)은 복원하지 않는다. 문서를 잠근 뒤 실제 원본 승인(Y)이 남은 자체승인만 복원한다.
        String bizType = String.valueOf(docLock.get("erpBizType"));
        if ("PM51".equals(bizType) || "PM52".equals(bizType)) {
            Map<String, Object> syncParam = new HashMap<>(paramMap);
            syncParam.put("docId", docLock.get("docId"));
            Map<String, Object> locked = am11Mapper.selectApprovalDocForUpdate(syncParam);
            if (locked != null && am11Mapper.syncTripSelfApproval(syncParam) > 0) {
                Map<String, Object> update = new HashMap<>(syncParam);
                update.put("nextStatus", "PROGRESS");
                update.put("currLineSeq", locked.get("currLineSeq"));
                update.put("currApproverId", locked.get("currApproverId"));
                update.put("currApproverNm", locked.get("currApproverNm"));
                update.put("pgmId", "AM_TRIP_SYNC");
                am11Mapper.updateApprovalDocStatus(update);
                docLock.put("docStatus", "PROGRESS");
            }
        }
        try {
            Map<String, Object> lineParam = new HashMap<>(paramMap);
            lineParam.put("docId", docLock.get("docId"));
            // 1차 판정(무잠금 빠른 경로): 정상 문서는 여기서 바로 빠진다
            if (findStuckBindingHead(am11Mapper.selectApprovalLineList(lineParam)) == null) {
                return Collections.emptyList();
            }

            // 동시 조회/승인 간 중복 개방·중복 알림 방지: 행을 잠근 뒤 재판정한다
            Map<String, Object> locked = am11Mapper.selectApprovalDocForUpdate(lineParam);
            if (locked == null) return Collections.emptyList();
            String docStatus = String.valueOf(locked.get("docStatus"));
            if (!"REQUEST".equals(docStatus) && !"PROGRESS".equals(docStatus) && !"POST_PROGRESS".equals(docStatus)) {
                return Collections.emptyList();
            }
            String erpBizType = String.valueOf(locked.get("erpBizType"));
            if (("PM07".equals(erpBizType) || "PM51".equals(erpBizType) || "PM52".equals(erpBizType) || "PM08".equals(erpBizType) || "WB24".equals(erpBizType) || "QM01".equals(erpBizType))
                    && am11Mapper.selectLinkedSourceCount(locked) == 0) {
                return Collections.emptyList();
            }

            List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(lineParam);
            Map<String, Object> head = findStuckBindingHead(lineList);
            if (head == null) return Collections.emptyList();

            String docId = String.valueOf(docLock.get("docId"));
            int headSeq = Integer.parseInt(String.valueOf(head.get("lineSeq")));
            Set<Integer> readyBefore = new HashSet<>();
            for (Map<String, Object> line : lineList) {
                if ("READY".equals(String.valueOf(line.get("lineStatus")).trim())) {
                    readyBefore.add(Integer.parseInt(String.valueOf(line.get("lineSeq"))));
                }
            }

            Map<String, Object> openParam = new HashMap<>(paramMap);
            openParam.put("docId", docLock.get("docId"));
            if (openParam.get("pgmId") == null) {
                openParam.put("pgmId", "AM11_RECONCILE");
            }

            // 문서 포인터를 먼저 정렬하고 단계를 연다: 중간 실패 시에도 다음 호출에서 재보정되도록(멱등)
            String targetDocStatus = "POST".equals(lineTypeOf(head)) ? "POST_PROGRESS" : docStatus;
            Map<String, Object> docUpdateParam = new HashMap<>(openParam);
            docUpdateParam.put("nextStatus", targetDocStatus);
            docUpdateParam.put("currLineSeq", headSeq);
            docUpdateParam.put("currApproverId", head.get("approverId"));
            docUpdateParam.put("currApproverNm", head.get("approverNm"));
            am11Mapper.updateApprovalDocStatus(docUpdateParam);
            docLock.put("docStatus", targetDocStatus);
            if ("POST_PROGRESS".equals(targetDocStatus)) {
                docLock.put("docStatusNm", "후결진행");
            }
            docLock.put("currLineSeq", headSeq);
            docLock.put("currApproverId", head.get("approverId"));
            docLock.put("currApproverNm", head.get("approverNm"));

            List<Map<String, Object>> opened = openStepAt(docId, headSeq, lineList, openParam);
            List<Map<String, Object>> newlyOpened = new ArrayList<>();
            for (Map<String, Object> line : opened) {
                if (readyBefore.contains(Integer.parseInt(String.valueOf(line.get("lineSeq"))))) {
                    newlyOpened.add(line);
                }
            }
            if (newlyOpened.isEmpty()) return Collections.emptyList();

            Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(lineParam);
            String docNo = (String) docLock.get("docNo");
            String docTitle = docInfo != null ? (String) docInfo.get("docTitle") : null;
            Map<String, Object> source = new HashMap<>(openParam);
            source.remove("todoNo");
            source.put("erpBizType", docLock.get("erpBizType"));
            source.put("erpBizKey", docLock.get("erpBizKey"));
            source.put("coCd", docLock.get("coCd"));
            source.put("docTitle", docTitle);

            try {
                Object firstApproverId = newlyOpened.get(0).get("approverId");
                for (Map<String, Object> line : newlyOpened) {
                    boolean isCoopLine = "COOP".equals(lineTypeOf(line));
                    // 리스너 APPROVE_NEXT 이벤트가 first 에게 10009 로 발송하므로 평문 중복 적재 제외
                    if (!isCoopLine && firstApproverId != null && firstApproverId.equals(line.get("approverId"))) {
                        continue;
                    }
                    Map<String, Object> notifParam = new HashMap<>();
                    notifParam.put("docId", docId);
                    notifParam.put("eventType", "APPROVE_NEXT");
                    notifParam.put("receiverId", line.get("approverId"));
                    notifParam.put("receiverNm", line.get("approverNm"));
                    notifParam.put("notifChannel", "KAKAO");
                    notifParam.put("notifTitle", isCoopLine
                            ? "[" + docNo + "] 협조 요청 문서가 도착했습니다"
                            : ("POST_PROGRESS".equals(targetDocStatus)
                                    ? "[" + docNo + "] 사후결재(후결) 요청 문서가 도착했습니다"
                                    : "[" + docNo + "] 결재 대기 문서가 도착했습니다"));
                    notifParam.put("notifMsg", isCoopLine
                            ? "협조(의견) 요청이 도착했습니다. 문서를 확인하여 협조 의견을 등록해 주십시오."
                            : ("POST_PROGRESS".equals(targetDocStatus)
                                    ? "사후결재(후결) 순번이 도래하였습니다. 문서를 확인하십시오."
                                    : "결재 순번이 도래하였습니다. 문서를 확인하십시오."));
                    Map<String, Object> lineSource = new HashMap<>(source);
                    lineSource.put("wb20TodoNo", line.get("wb20TodoNo"));
                    lineSource.put("todoDiv2CodeId", line.get("wb20Div2CodeId"));
                    enqueueApprovalNotification(notifParam, lineSource);
                }
            } catch (Exception ne) {
                logger.warn("커서 보정 알림 큐 적재 경고: docId={}", docId, ne);
            }

            Map<String, Object> first = newlyOpened.get(0);
            Map<String, Object> eventSource = new HashMap<>(source);
            eventSource.remove("todoNo");
            eventSource.put("wb20TodoNo", first.get("wb20TodoNo"));
            eventSource.put("todoDiv2CodeId", first.get("wb20Div2CodeId"));
            eventSource.put("currLineSeq", first.get("lineSeq"));
            if (first.get("wb20Div2CodeId") != null) {
                eventSource.put("rcvTodoDiv2CodeId", first.get("wb20Div2CodeId"));
            }
            if (first.get("wb20SanctnSn") != null) {
                eventSource.put("rcvSanctnSn", first.get("wb20SanctnSn"));
            }
            if ("PM51".equals(bizType) || "PM52".equals(bizType)) {
                int receiverSeq = Integer.parseInt(String.valueOf(first.get("lineSeq")));
                for (Map<String, Object> previous : lineList) {
                    if (Integer.parseInt(String.valueOf(previous.get("lineSeq"))) < receiverSeq
                            && "APPROVED".equals(previous.get("lineStatus"))
                            && ("APPR".equals(lineTypeOf(previous)) || "AGREE".equals(lineTypeOf(previous)))) {
                        eventSource.put("notificationSenderId", valueOf(previous.get("actualUserId")).isEmpty()
                                ? previous.get("approverId") : previous.get("actualUserId"));
                        eventSource.put("notificationSenderNm", valueOf(previous.get("actualUserNm")).isEmpty()
                                ? previous.get("approverNm") : previous.get("actualUserNm"));
                    }
                }
            }
            eventPublisher.publishEvent(new ApprovalEvent(
                "APPROVE_NEXT", docId, docNo, docTitle,
                (String) docLock.get("draUserId"), docInfo != null ? (String) docInfo.get("draUserNm") : "",
                (String) first.get("approverId"), (String) first.get("approverNm"), eventSource
            ));
            return newlyOpened;
        } catch (Exception e) {
            logger.warn("비-CR02 결재 커서 보정 실패(무시하고 진행): docId={}", docLock.get("docId"), e);
            return Collections.emptyList();
        }
    }

    private void writeAudit(Map<String, Object> paramMap, Map<String, Object> docInfo,
                            String eventType, String detail) {
        if (paramMap.get("userId") == null || docInfo == null || docInfo.get("docId") == null) {
            logger.warn("감사로그 기록 생략: 사용자 또는 문서 식별정보가 없습니다.");
            return;
        }
        Map<String, Object> audit = new HashMap<>();
        audit.put("docId", docInfo.get("docId"));
        audit.put("docNo", docInfo.get("docNo"));
        audit.put("eventType", eventType);
        audit.put("userId", paramMap.get("userId"));
        audit.put("userNm", paramMap.get("userNm"));
        audit.put("deptNm", paramMap.get("deptNm"));
        audit.put("clientIp", paramMap.get("clientIp"));
        audit.put("eventDetail", ApprovalSecurityUtil.maskSensitiveData(detail));
        am11Mapper.insertAuditLog(audit);
    }

    // 문서 열람 권한 검증 (기안자, 결재선 포함자, 대결자, 시스템 관리자)
    private boolean isAuthorizedDocViewer(String userId, Map<String, Object> docInfo, List<Map<String, Object>> lineList) {
        if (userId == null || userId.trim().isEmpty() || docInfo == null) return false;

        // 1. 기안자 본인
        String draUserId = (String) docInfo.get("draUserId");
        if (userId.equals(draUserId)) return true;

        // 2. 결재선에 포함된 자 (결재, 합의, 협조, 참조)
        if (lineList != null) {
            for (Map<String, Object> line : lineList) {
                if (userId.equals(line.get("approverId"))) return true;

                // 3. 대결자 권한 확인
                Map<String, Object> delegParam = new HashMap<>();
                delegParam.put("originUserId", line.get("approverId"));
                delegParam.put("delegateUserId", userId);
                if (am11Mapper.selectActiveDelegation(delegParam) != null) {
                    return true;
                }
            }
        }

        // 4. 시스템 관리자 (AUTH001)
        return isSystemAdmin(userId);
    }

    // 서버 사이드 시스템 관리자(AUTH001) 권한 검증
    private boolean isSystemAdmin(String userId) {
        if (userId == null || userId.trim().isEmpty()) return false;
        try {
            String authInfo = am11Mapper.selectUserAuthInfo(userId);
            if (authInfo != null && (authInfo.contains("AUTH001") || authInfo.contains("ADMIN"))) {
                return true;
            }
        } catch (Exception e) {
            logger.warn("사용자 시스템 관리자 권한 조회 오류: userId={}", userId, e);
        }
        return false;
    }

    // 헬퍼 메소드: 기안자 조직정보 Snapshot 채우기
    private void enrichDrafterSnapshot(Map<String, Object> paramMap, String userId) {
        Map<String, Object> orgInfo = am11Mapper.selectUserOrgSnapshot(userId);
        if (orgInfo != null) {
            paramMap.put("draUserId", orgInfo.get("userId"));
            paramMap.put("draUserNm", orgInfo.get("userNm"));
            paramMap.put("draDeptId", orgInfo.get("deptId"));
            paramMap.put("draDeptNm", orgInfo.get("deptNm"));
            paramMap.put("draLevelCd", orgInfo.get("levelCd"));
            paramMap.put("draLevelNm", orgInfo.get("levelNm"));
            paramMap.put("draDutyCd", orgInfo.get("dutyCd"));
            paramMap.put("draDutyNm", orgInfo.get("dutyNm"));
            if (!paramMap.containsKey("coCd") || paramMap.get("coCd") == null) {
                paramMap.put("coCd", orgInfo.get("coCd"));
            }
            if (!paramMap.containsKey("userNm") || paramMap.get("userNm") == null || String.valueOf(paramMap.get("userNm")).trim().isEmpty()) {
                paramMap.put("userNm", orgInfo.get("userNm"));
            }
            if (!paramMap.containsKey("deptNm") || paramMap.get("deptNm") == null || String.valueOf(paramMap.get("deptNm")).trim().isEmpty()) {
                paramMap.put("deptNm", orgInfo.get("deptNm"));
            }
            if (!paramMap.containsKey("levelNm") || paramMap.get("levelNm") == null || String.valueOf(paramMap.get("levelNm")).trim().isEmpty()) {
                paramMap.put("levelNm", orgInfo.get("levelNm"));
            }
        }
    }

    // 헬퍼 메소드: 기존 결재선의 approverId → lineType 맵 캡처
    private Map<String, String> captureLineTypeMap(String docId) {
        Map<String, String> prevLineTypeMap = new HashMap<>();
        Map<String, Object> queryParam = new HashMap<>();
        queryParam.put("docId", docId);
        List<Map<String, Object>> prevLines = am11Mapper.selectApprovalLineList(queryParam);
        if (prevLines != null) {
            for (Map<String, Object> line : prevLines) {
                String approverId = (String) line.get("approverId");
                String lineType = (String) line.get("lineType");
                if (approverId != null) {
                    prevLineTypeMap.put(approverId, lineType != null ? lineType : "APPR");
                }
            }
        }
        return prevLineTypeMap;
    }

    // 헬퍼 메소드: 결재선 Snapshot 일괄 등록
    private void saveApprovalLines(String docId, Map<String, Object> paramMap, String firstStatus) {
        Map<String, String> prevLineTypeMap = captureLineTypeMap(docId);
        paramMap.put("_prevLineTypeMap", prevLineTypeMap);
        am11Mapper.deleteApprovalLines(paramMap);
        insertApprovalLinesSnapshot(docId, paramMap, firstStatus);
    }

    // 헬퍼 메소드: 결재선 Snapshot 재삽입 (무알림 재빌드용)
    private void insertApprovalLinesSnapshot(String docId, Map<String, Object> paramMap, String firstStatus) {
        List<Map<String, Object>> lineList = parseLineList(paramMap.get("lineList"));
        if (lineList != null && !lineList.isEmpty()) {
            @SuppressWarnings("unchecked")
            Map<String, String> prevLineTypeMap = (Map<String, String>) paramMap.get("_prevLineTypeMap");
            if (prevLineTypeMap == null) {
                prevLineTypeMap = new HashMap<>();
            }

            int firstPendingSeq = resolveFirstPendingSeq(lineList, paramMap, prevLineTypeMap);
            boolean activateInitialStep = !"READY".equals(firstStatus);
            List<String> preservedLineTypes = new ArrayList<>(lineList.size());
            for (Map<String, Object> line : lineList) {
                String approverId = (String) line.get("approverId");
                String incomingLineType = line.get("lineType") != null && !String.valueOf(line.get("lineType")).trim().isEmpty()
                        ? String.valueOf(line.get("lineType")).trim() : null;
                preservedLineTypes.add(incomingLineType != null
                        ? incomingLineType
                        : prevLineTypeMap.getOrDefault(approverId, "APPR"));
            }
            // 첫 구속 단계 멤버 집합 계산: firstPendingSeq + 연속 AGREE (중간 COOP/REF 및 기승인 AGREE는 건너뜀)
            Set<Integer> initialStepSeqs = new HashSet<>();
            if (activateInitialStep && firstPendingSeq <= lineList.size()) {
                initialStepSeqs.add(firstPendingSeq);
                String firstType = preservedLineTypes.get(firstPendingSeq - 1);
                if ("APPR".equals(firstType) || "AGREE".equals(firstType)) {
                    for (int idx = firstPendingSeq; idx < lineList.size(); idx++) {
                        String t = preservedLineTypes.get(idx);
                        if (isNonBindingStepSkipType(t)) {
                            continue;
                        }
                        if ("AGREE".equals(t)) {
                            if (!"Y".equals(lineList.get(idx).get("sourceApproved"))) {
                                initialStepSeqs.add(idx + 1);
                            }
                            continue;
                        }
                        break;
                    }
                }
            }

            int seq = 1;
            for (int idx = 0; idx < lineList.size(); idx++) {
                Map<String, Object> line = lineList.get(idx);
                String approverId = (String) line.get("approverId");
                Map<String, Object> approverOrg = am11Mapper.selectUserOrgSnapshot(approverId);

                Map<String, Object> lineParam = new HashMap<>(paramMap);
                lineParam.remove("creatId");
                lineParam.remove("creatPgm");
                lineParam.remove("creatDttm");
                lineParam.remove("_prevLineTypeMap");
                lineParam.put("docId", docId);
                lineParam.put("lineSeq", seq);

                String preservedLineType = preservedLineTypes.get(idx);
                lineParam.put("lineType", preservedLineType);
                lineParam.put("wb20TodoKey", line.get("wb20TodoKey"));
                lineParam.put("wb20CoCd", line.get("wb20CoCd"));
                lineParam.put("wb20TodoNo", line.get("wb20TodoNo"));
                lineParam.put("wb20SanctnSn", line.get("wb20SanctnSn"));
                lineParam.put("wb20Div1CodeId", line.get("wb20Div1CodeId"));
                lineParam.put("wb20Div2CodeId", line.get("wb20Div2CodeId"));

                // 첫 번째 병렬 결재 단계(헤드 + 연속 AGREE)와 선행 구속 결재가 없는 COOP만 PENDING으로 개방
                if ("Y".equals(line.get("sourceApproved"))) {
                    lineParam.put("lineStatus", "APPROVED");
                } else if (activateInitialStep && initialStepSeqs.contains(seq)) {
                    lineParam.put("lineStatus", "PENDING");
                } else if (activateInitialStep && "COOP".equals(preservedLineType) && seq < firstPendingSeq) {
                    lineParam.put("lineStatus", "PENDING");
                } else {
                    lineParam.put("lineStatus", "READY");
                }

                if (approverOrg != null) {
                    lineParam.put("approverId", approverOrg.get("userId"));
                    lineParam.put("approverNm", approverOrg.get("userNm"));
                    lineParam.put("deptId", approverOrg.get("deptId"));
                    lineParam.put("deptNm", approverOrg.get("deptNm"));
                    lineParam.put("levelCd", approverOrg.get("levelCd"));
                    lineParam.put("levelNm", approverOrg.get("levelNm"));
                    lineParam.put("dutyCd", approverOrg.get("dutyCd"));
                    lineParam.put("dutyNm", approverOrg.get("dutyNm"));
                } else {
                    lineParam.put("approverId", approverId);
                    lineParam.put("approverNm", line.get("approverNm"));
                    lineParam.put("deptId", line.get("deptId"));
                    lineParam.put("deptNm", line.get("deptNm"));
                }

                am11Mapper.insertApprovalLine(lineParam);
                seq++;
            }
        }
    }

    /**
     * 신규 결재선에서 첫 구속(APPR/AGREE) 라인의 LINE_SEQ(1-base).
     * 미승인 구속 라인이 전혀 없고 미승인 후결(POST) 라인이 있으면 첫 POST 라인의 LINE_SEQ를 반환한다. 없으면 size+1.
     * lineType 판정은 insert 저장 규칙(요청값 → 기존값 → APPR)과 동일하게 맞춘다.
     */
    private int resolveFirstPendingSeq(List<Map<String, Object>> lineList, Map<String, Object> paramMap,
                                       Map<String, String> prevLineTypeMap) {
        int autoCnt = paramMap.get("autoApprovedCount") == null ? 0
                : Math.max(0, Math.min(Integer.parseInt(String.valueOf(paramMap.get("autoApprovedCount"))), lineList.size()));
        int firstPostSeq = -1;
        for (int i = autoCnt; i < lineList.size(); i++) {
            Map<String, Object> line = lineList.get(i);
            if ("Y".equals(line.get("sourceApproved"))) continue;
            Object raw = line.get("lineType");
            String incoming = raw == null ? "" : String.valueOf(raw).trim();
            String effective = incoming.isEmpty()
                    ? prevLineTypeMap.getOrDefault(String.valueOf(line.get("approverId")), "APPR") : incoming;
            if ("APPR".equals(effective) || "AGREE".equals(effective)) return i + 1;
            if ("POST".equals(effective) && firstPostSeq < 0) firstPostSeq = i + 1;
        }
        return firstPostSeq > 0 ? firstPostSeq : lineList.size() + 1;
    }

    // 헬퍼 메소드: Object -> List<Map<String, Object>> 안전 변환
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseLineList(Object raw) {
        if (raw == null) return null;
        if (raw instanceof List) {
            return (List<Map<String, Object>>) raw;
        }
        if (raw instanceof String) {
            String str = ((String) raw).trim();
            if (str.isEmpty()) return null;
            try {
                return objectMapper.readValue(str, new TypeReference<List<Map<String, Object>>>() {});
            } catch (Exception e) {
                logger.error("결재선 JSON 파싱 오류: {}", str, e);
            }
        }
        return null;
    }

    /**
     * WB20 링크값 보존용 coalesce: 요청값이 있으면 그대로, 없으면(null/공백) 변경 전 결재선(prevLine)의 값을 유지.
     * 결재선 수정(재삽입) 시 WB20_TODO_KEY/NO/SANCTN_SN/DIV1/DIV2/CO_CD 연계정보가 NULL로 사라지는 것을 방지한다.
     */
    private Object coalesceLink(Object requestVal, Map<String, Object> prevLine, String key) {
        if (requestVal != null && !String.valueOf(requestVal).trim().isEmpty()) {
            return requestVal;
        }
        return prevLine != null ? prevLine.get(key) : null;
    }

    @Override
    public Map<String, Object> recordDocumentRead(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        String docId = (String) paramMap.get("docId");
        String userId = (String) paramMap.get("userId");
        if (docId == null || docId.trim().isEmpty() || userId == null || userId.trim().isEmpty()) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "문서 ID 또는 사용자 ID가 유효하지 않습니다.");
            return resultMap;
        }

        // 문서 열람 권한 검증 (기안자, 결재선/참조선 포함자, 대결자, 관리자)
        Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(paramMap);
        List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(paramMap);
        if (!isAuthorizedDocViewer(userId, docInfo, lineList)) {
            resultMap.put("resultCode", "403");
            resultMap.put("resultMessage", "해당 결재문서에 대한 열람 권한이 없습니다.");
            return resultMap;
        }

        // 사용자 조직정보 Snapshot 채우기 (deptNm 등)
        Map<String, Object> userOrg = am11Mapper.selectUserOrgSnapshot(userId);
        if (userOrg != null) {
            paramMap.put("userNm", userOrg.get("userNm"));
            paramMap.put("deptNm", userOrg.get("deptNm"));
        }

        am11Mapper.mergeDocReadStatus(paramMap);
        resultMap.put("resultCode", "200");
        resultMap.put("resultMessage", "문서 열람 상태가 정상 반영되었습니다.");
        return resultMap;
    }

    @Override
    public List<Map<String, Object>> selectDocReadList(Map<String, Object> paramMap) {
        String userId = (String) paramMap.get("userId");
        Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(paramMap);
        if (docInfo == null) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(paramMap);
        if (!isAuthorizedDocViewer(userId, docInfo, lineList)) {
            logger.warn("문서 열람 이력 목록 조회 권한 없음: docId={}, userId={}", paramMap.get("docId"), userId);
            throw new RuntimeException("해당 결재문서의 열람 이력을 조회할 권한이 없습니다.");
        }
        return am11Mapper.selectDocReadList(paramMap);
    }

    @Override
    public Map<String, Object> resyncApprovalLinesPreApproval(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("resultCode", "200");

        try {
            String docId = (String) paramMap.get("docId");

            if (docId == null || docId.trim().isEmpty()) {
                String erpBizKey = (String) paramMap.get("erpBizKey");
                String coCd = (String) paramMap.get("coCd");
                String histNo = (String) paramMap.get("histNo");

                if (erpBizKey == null || erpBizKey.trim().isEmpty()) {
                    resultMap.put("skipped", true);
                    resultMap.put("reason", "docId 또는 erpBizKey 없음");
                    return resultMap;
                }

                if (coCd == null || coCd.trim().isEmpty()) {
                    coCd = "GUN";
                }
                if (histNo == null || histNo.trim().isEmpty()) {
                    histNo = "1";
                }

                Map<String, Object> docIdParam = new HashMap<>();
                docIdParam.put("erpBizKey", erpBizKey);
                docIdParam.put("coCd", coCd);
                docIdParam.put("todoDiv2CodeId", "TODODIV2100");
                docIdParam.put("histNo", histNo);
                docId = am11Mapper.selectDocIdByBizKey(docIdParam);

                if (docId == null || docId.trim().isEmpty()) {
                    resultMap.put("skipped", true);
                    resultMap.put("reason", "AM 문서 미존재");
                    return resultMap;
                }

                paramMap.put("docId", docId);
            }

            Map<String, Object> docInfo = am11Mapper.selectApprovalDocForUpdate(paramMap);
            if (docInfo == null) {
                resultMap.put("skipped", true);
                resultMap.put("reason", "결재 문서 조회 실패");
                return resultMap;
            }

            List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(paramMap);

            for (Map<String, Object> line : lineList) {
                if ("APPROVED".equals(line.get("lineStatus"))) {
                    resultMap.put("skipped", true);
                    resultMap.put("reason", "이미 승인된 결재선 있음 (진행 중 상태)");
                    return resultMap;
                }
            }

            if (hasBindingApprovalHistory(lineList)) {
                resultMap.put("skipped", true);
                resultMap.put("reason", "결재 진행 중 상태 (구속 결재 처리 이력 있음)");
                return resultMap;
            }

            List<Map<String, Object>> incomingLineList = parseLineList(paramMap.get("lineList"));
            if (incomingLineList == null || incomingLineList.isEmpty()) {
                resultMap.put("skipped", true);
                resultMap.put("reason", "재동기화할 결재선 없음");
                return resultMap;
            }

            for (Map<String, Object> line : incomingLineList) {
                if ("Y".equals(line.get("sourceApproved"))) {
                    resultMap.put("skipped", true);
                    resultMap.put("reason", "들어오는 결재선에 승인 상태 있음 (WB20 sourceApproved=Y)");
                    return resultMap;
                }
            }

            String firstLineStatus = "READY";
            if (!lineList.isEmpty()) {
                Map<String, Object> firstLine = lineList.get(0);
                firstLineStatus = (String) firstLine.get("lineStatus");
            }

            Map<String, Object> rebuildParam = new HashMap<>(paramMap);
            rebuildParam.put("docId", docId);
            rebuildParam.put("lineList", incomingLineList);
            rebuildParam.put("autoApprovedCount", 0);

            Map<String, String> prevLineTypeMap = captureLineTypeMap(docId);
            rebuildParam.put("_prevLineTypeMap", prevLineTypeMap);

            int cursorSeq = resolveFirstPendingSeq(incomingLineList, rebuildParam, prevLineTypeMap);
            if (cursorSeq > incomingLineList.size()) {
                resultMap.put("skipped", true);
                resultMap.put("reason", "재동기화할 구속(결재/합의) 결재선 없음");
                return resultMap;
            }

            am11Mapper.deleteApprovalLines(rebuildParam);
            insertApprovalLinesSnapshot(docId, rebuildParam, firstLineStatus);

            if (!incomingLineList.isEmpty()) {
                Map<String, Object> firstApprover = incomingLineList.get(cursorSeq - 1);
                Map<String, Object> docUpdateParam = new HashMap<>();
                docUpdateParam.put("docId", docId);
                // 진행 전 재빌드는 문서 상태를 변경하지 않는다: 기존 DOC_STATUS를 그대로 보존
                // (updateApprovalDocStatus는 DOC_STATUS=#{nextStatus}를 무조건 세팅하므로 null이면 상태가 유실됨)
                docUpdateParam.put("nextStatus", docInfo.get("docStatus"));
                docUpdateParam.put("currLineSeq", cursorSeq);
                docUpdateParam.put("currApproverId", firstApprover.get("approverId"));
                docUpdateParam.put("currApproverNm", firstApprover.get("approverNm"));
                docUpdateParam.put("userId", paramMap.get("userId"));
                docUpdateParam.put("pgmId", paramMap.get("pgmId"));
                am11Mapper.updateApprovalDocStatus(docUpdateParam);
            }

            resultMap.put("rebuilt", true);
            resultMap.put("lineCount", incomingLineList.size());

        } catch (Exception e) {
            logger.error("무알림 결재선 재동기화 중 오류: ", e);
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "결재선 재동기화 중 오류가 발생했습니다: " + e.getMessage());
        }

        return resultMap;
    }

    @Override
    public Map<String, Object> changeApprovalLines(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        String docId = (String) paramMap.get("docId");
        String userId = (String) paramMap.get("userId");
        String changeReason = (String) paramMap.get("changeReason");

        if (changeReason == null || changeReason.trim().isEmpty()) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "결재선 변경 사유를 반드시 입력해야 합니다.");
            return resultMap;
        }

        // 1. 비관적 Lock (동시 결재 진행 차단)
        Map<String, Object> docLock;
        try {
            docLock = am11Mapper.selectApprovalDocForUpdate(paramMap);
        } catch (Exception e) {
            logger.warn("동시성 충돌 감지 (Lock 실패): docId={}", docId, e);
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 결재 처리 중인 문서입니다. 잠시 후 다시 시도하십시오.");
            return resultMap;
        }

        if (docLock == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "결재 대상을 찾을 수 없습니다.");
            return resultMap;
        }

        reconcileCompletedDocStatusIfNeeded(paramMap, docLock);
        String docStatus = (String) docLock.get("docStatus");
        if (!"REQUEST".equals(docStatus) && !"PROGRESS".equals(docStatus) && !"POST_PROGRESS".equals(docStatus)) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "진행 중인 결재 문서만 결재선을 변경할 수 있습니다. (현재 상태: " + docStatus + ")");
            return resultMap;
        }

        // 2. 서버 사이드 권한 엄격 검증: 기안자 본인, 현재 결재 순번자(또는 활성 대결자), 시스템 관리자(AUTH001)만 변경 가능
        String draUserId = (String) docLock.get("draUserId");
        String currApproverId = (String) docLock.get("currApproverId");
        boolean isAdmin = isSystemAdmin(userId);
        boolean isDelegateOfCurr = false;
        if (currApproverId != null && !currApproverId.trim().isEmpty() && !userId.equals(currApproverId)) {
            Map<String, Object> delegParam = new HashMap<>();
            delegParam.put("originUserId", currApproverId);
            delegParam.put("delegateUserId", userId);
            isDelegateOfCurr = am11Mapper.selectActiveDelegation(delegParam) != null;
        }
        boolean isAuthorized = userId.equals(draUserId) || userId.equals(currApproverId) || isDelegateOfCurr || isAdmin;
        if (!isAuthorized) {
            resultMap.put("resultCode", "403");
            resultMap.put("resultMessage", "기안자 또는 현재 결재자만 결재선을 변경할 수 있습니다.");
            return resultMap;
        }

        // 3. 변경 전 결재선 목록 조회 (Snapshot용)
        List<Map<String, Object>> beforeLineList = am11Mapper.selectApprovalLineList(paramMap);

        // 2-1. 동시성 확인: 화면이 로드한 시점의 진행정보(결재순번/문서상태)와 현재 DB가 다르면
        // (그 사이 다른 사용자가 결재/반려하여 진행이 바뀐 것) 결재선 변경을 거부한다.
        String expectedCurrLineSeq = paramMap.get("expectedCurrLineSeq") == null ? null : String.valueOf(paramMap.get("expectedCurrLineSeq")).trim();
        String expectedDocStatus = paramMap.get("expectedDocStatus") == null ? null : String.valueOf(paramMap.get("expectedDocStatus")).trim();
        if (expectedCurrLineSeq != null && !expectedCurrLineSeq.isEmpty()) {
            String curSeqStr = String.valueOf(docLock.get("currLineSeq"));
            boolean seqMismatch = !expectedCurrLineSeq.equals(curSeqStr);
            boolean statusMismatch = expectedDocStatus != null && !expectedDocStatus.isEmpty()
                    && !expectedDocStatus.equals(String.valueOf(docLock.get("docStatus")));
            if (seqMismatch || statusMismatch) {
                logger.warn("[결재선변경] 동시성 충돌: 화면 진행정보 불일치. docId={}, expectedSeq={}, curSeq={}, expectedStatus={}, curStatus={}",
                        docId, expectedCurrLineSeq, curSeqStr, expectedDocStatus, docLock.get("docStatus"));
                resultMap.put("resultCode", "409");
                resultMap.put("resultMessage", "결재 진행정보가 변경되었습니다(다른 사용자가 결재/반려). 화면을 새로고침한 후 다시 시도하십시오.");
                return resultMap;
            }
        }

        // 신규 잔여 결재선 파싱
        List<Map<String, Object>> rawNewLines = parseLineList(paramMap.get("lineList"));
        if (rawNewLines == null || rawNewLines.isEmpty()) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "변경할 결재선 목록이 비어있습니다. 최소 1명 이상의 잔여 결재자를 지정하십시오.");
            return resultMap;
        }

        // 4. 기승인 순번 불변성 강제 보장 및 중복 지정 검증
        Set<String> approvedUserIds = new HashSet<>();
        for (Map<String, Object> prevLine : beforeLineList) {
            int prevSeq = Integer.parseInt(String.valueOf(prevLine.get("lineSeq")));
            if (isProcessedLine(prevLine)) {
                approvedUserIds.add((String) prevLine.get("approverId"));
            }
        }

        List<Map<String, Object>> newLines = new ArrayList<>();
        for (Map<String, Object> newLine : rawNewLines) {
            String apprvId = (String) newLine.get("approverId");
            if (approvedUserIds.contains(apprvId)) {
                // 기승인자가 전체 목록에 포함되어 넘어온 경우, 기승인 상태 보존을 위해 건너뜀
                logger.info("기승인 완료 결재자({}): 잔여 결재선 등록 대상에서 제외하여 기존 승인 상태 불변 보존", apprvId);
                continue;
            }
            newLines.add(newLine);
        }

        if (newLines.isEmpty()) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "변경할 잔여 결재선이 비어있거나 모두 기승인된 결재자입니다. 최소 1명 이상의 신규 잔여 결재자를 지정하십시오.");
            return resultMap;
        }

        // 진행 중(REQUEST/PROGRESS) 문서에는 최소 1명의 구속(APPR/AGREE) 결재자가 유지되어야 함
        int bindingIdx = firstBindingIndex(newLines, 0);
        if (("REQUEST".equals(docStatus) || "PROGRESS".equals(docStatus)) && bindingIdx >= newLines.size()) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "진행 중인 결재 문서에는 최소 1명 이상의 결재 또는 합의자가 남아있어야 합니다.");
            return resultMap;
        }

        // 5. 미처리(READY/PENDING) 결재선만 원자적 삭제 (처리완료 라인은 위치와 무관하게 보존)
        am11Mapper.deleteRemainingApprovalLines(paramMap);

        // 6. 신규 잔여 결재선 등록. 보존 라인(처리완료) 최대 순번 다음부터 순차 부여해 PK 충돌을 피한다.
        int keptMaxSeq = 0;
        for (Map<String, Object> prevLine : beforeLineList) {
            if (!isProcessedLine(prevLine)) continue;
            keptMaxSeq = Math.max(keptMaxSeq, Integer.parseInt(String.valueOf(prevLine.get("lineSeq"))));
        }
        int startSeq = keptMaxSeq + 1;
        int nextSeq = startSeq;
        // 커서는 신규 결재선의 첫 구속(APPR/AGREE) 단계(헤드 + 연속 AGREE, 중간 COOP/REF 건너뜀). POST_PROGRESS에서는 첫 POST 라인.
        int cursorSeq = -1;
        Set<Integer> cursorStepSeqs = new HashSet<>();
        if (bindingIdx < newLines.size()) {
            cursorSeq = startSeq + bindingIdx;
            cursorStepSeqs.add(cursorSeq);
            for (int i = bindingIdx + 1; i < newLines.size(); i++) {
                String t = lineTypeOf(newLines.get(i));
                if (isNonBindingStepSkipType(t)) {
                    continue;
                }
                if ("AGREE".equals(t)) {
                    cursorStepSeqs.add(startSeq + i);
                } else {
                    break;
                }
            }
        } else if ("POST_PROGRESS".equals(docStatus)) {
            for (int i = 0; i < newLines.size(); i++) {
                if ("POST".equals(lineTypeOf(newLines.get(i)))) {
                    cursorSeq = startSeq + i;
                    cursorStepSeqs.add(cursorSeq);
                    break;
                }
            }
        }
        String nextFirstApproverId = null;
        String nextFirstApproverNm = null;

        // 재삽입 시 WB20 링크 보존: 변경 전 결재선(beforeLineList)의 WB20_* 값을 approverId로 찾아
        // 요청에 없으면 기존 값을 유지한다(수정 시 링크가 NULL로 사라지는 문제 방지).
        Map<String, Map<String, Object>> beforeByApprover = new HashMap<>();
        for (Map<String, Object> prevLine : beforeLineList) {
            Object prevApproverId = prevLine.get("approverId");
            if (prevApproverId != null) {
                beforeByApprover.put(String.valueOf(prevApproverId), prevLine);
            }
        }

        for (Map<String, Object> line : newLines) {
            String approverId = (String) line.get("approverId");
            Map<String, Object> approverOrg = am11Mapper.selectUserOrgSnapshot(approverId);
            Map<String, Object> prevLine = beforeByApprover.get(approverId);
            boolean sameDiv1Group = prevLine != null
                    && isRefLineType(lineTypeOf(prevLine)) == isRefLineType(lineTypeOf(line));

            // WB20 링크 복원: 동일 DIV1 그룹(결재그룹 <-> 참조그룹 전환 아님)일 때만 기존 링크를 유지한다.
            // REF <-> APPR/AGREE/COOP/POST 전환 시에는 링크를 비워 WB20에서 기존 그룹 행 삭제 후 올바른 DIV1/DIV2로 재생성한다.
            Map<String, Object> linkSource = sameDiv1Group ? prevLine : null;
            Object lnkTodoKey = sameDiv1Group ? coalesceLink(line.get("wb20TodoKey"), linkSource, "wb20TodoKey") : null;
            Object lnkCoCd = sameDiv1Group ? coalesceLink(line.get("wb20CoCd"), linkSource, "wb20CoCd") : null;
            Object lnkTodoNo = sameDiv1Group ? coalesceLink(line.get("wb20TodoNo"), linkSource, "wb20TodoNo") : null;
            Object lnkSanctnSn = sameDiv1Group ? coalesceLink(line.get("wb20SanctnSn"), linkSource, "wb20SanctnSn") : null;
            Object lnkDiv1 = sameDiv1Group ? coalesceLink(line.get("wb20Div1CodeId"), linkSource, "wb20Div1CodeId") : null;
            Object lnkDiv2 = sameDiv1Group ? coalesceLink(line.get("wb20Div2CodeId"), linkSource, "wb20Div2CodeId") : null;
            line.put("wb20TodoKey", lnkTodoKey);
            line.put("wb20CoCd", lnkCoCd);
            line.put("wb20TodoNo", lnkTodoNo);
            line.put("wb20SanctnSn", lnkSanctnSn);
            line.put("wb20Div1CodeId", lnkDiv1);
            line.put("wb20Div2CodeId", lnkDiv2);

            Map<String, Object> lineParam = new HashMap<>(paramMap);
            lineParam.remove("creatId");
            lineParam.remove("creatPgm");
            lineParam.remove("creatDttm");
            lineParam.put("docId", docId);
            lineParam.put("lineSeq", nextSeq);
            String resolvedType = line.get("lineType") != null ? String.valueOf(line.get("lineType")) : "APPR";
            lineParam.put("lineType", resolvedType);
            lineParam.put("wb20TodoKey", lnkTodoKey);
            lineParam.put("wb20CoCd", lnkCoCd);
            lineParam.put("wb20TodoNo", lnkTodoNo);
            lineParam.put("wb20SanctnSn", lnkSanctnSn);
            lineParam.put("wb20Div1CodeId", lnkDiv1);
            lineParam.put("wb20Div2CodeId", lnkDiv2);

            if (cursorStepSeqs.contains(nextSeq)) {
                lineParam.put("lineStatus", "PENDING");
                if (nextSeq == cursorSeq) {
                    nextFirstApproverId = (approverOrg != null) ? (String) approverOrg.get("userId") : approverId;
                    nextFirstApproverNm = (approverOrg != null) ? (String) approverOrg.get("userNm") : (String) line.get("approverNm");
                }
            } else if ("COOP".equals(resolvedType) && (bindingIdx >= newLines.size() || nextSeq < cursorSeq)) {
                // 선행 구속 결재가 남아있지 않은 순번 도래 협조(COOP)만 PENDING으로 개방
                lineParam.put("lineStatus", "PENDING");
            } else {
                lineParam.put("lineStatus", "READY");
            }

            if (approverOrg != null) {
                lineParam.put("approverId", approverOrg.get("userId"));
                lineParam.put("approverNm", approverOrg.get("userNm"));
                lineParam.put("deptId", approverOrg.get("deptId"));
                lineParam.put("deptNm", approverOrg.get("deptNm"));
                lineParam.put("levelCd", approverOrg.get("levelCd"));
                lineParam.put("levelNm", approverOrg.get("levelNm"));
                lineParam.put("dutyCd", approverOrg.get("dutyCd"));
                lineParam.put("dutyNm", approverOrg.get("dutyNm"));
            } else {
                lineParam.put("approverId", approverId);
                lineParam.put("approverNm", line.get("approverNm"));
                lineParam.put("deptId", line.get("deptId"));
                lineParam.put("deptNm", line.get("deptNm"));
            }

            // CREAT 필드 보존: 변경 전 라인이 있으면 원본값, 없으면 문서 기안자 라인의 값 상속
            String creatId = null;
            String creatPgm = null;
            String creatDttm = null;
            if (prevLine != null) {
                creatId = (String) prevLine.get("creatId");
                creatPgm = (String) prevLine.get("creatPgm");
                creatDttm = (String) prevLine.get("creatDttm");
            } else if (!beforeLineList.isEmpty()) {
                Map<String, Object> firstLine = beforeLineList.get(0);
                creatId = (String) firstLine.get("creatId");
                creatPgm = (String) firstLine.get("creatPgm");
                creatDttm = (String) firstLine.get("creatDttm");
            }
            lineParam.put("creatId", creatId);
            lineParam.put("creatPgm", creatPgm);
            lineParam.put("creatDttm", creatDttm);

            am11Mapper.insertApprovalLine(lineParam);
            nextSeq++;
        }

        // AM 변경 결재선을 WB20 원본문서에도 동일 트랜잭션으로 반영한다.
        Object erpBizKey = docLock.get("erpBizKey");
        logger.info("[AM→WB sync] 호출부 도달. docId={}, erpBizType={}, erpBizKey={}, coCd={}, wb20SvcNull={}, newLines.size={}",
                docId, docLock.get("erpBizType"), erpBizKey, docLock.get("coCd"),
                (wb20Svc == null), (newLines == null ? "null" : newLines.size()));
        List<Map<String, Object>> wb20LinkResults = new ArrayList<>();
        if (erpBizKey != null && !String.valueOf(erpBizKey).trim().isEmpty() && wb20Svc != null) {
            Map<String, Object> wb20SyncParam = new HashMap<>();
            wb20SyncParam.put("todoNo", String.valueOf(erpBizKey));
            wb20SyncParam.put("coCd", String.valueOf(docLock.get("coCd")));
            wb20SyncParam.put("userId", paramMap.get("userId"));
            String docHistNo = valueOf(docLock.get("histNo"));
            if ("CR02".equals(valueOf(docLock.get("erpBizType"))) && !docHistNo.isEmpty()) {
                wb20SyncParam.put("histNo", docHistNo);
            }
            wb20SyncParam.put("lineList", newLines);
            String stageTodoDiv2CodeIds = resolveStageTodoDiv2CodeIds(paramMap, docLock, beforeLineList, newLines);
            if (!stageTodoDiv2CodeIds.isEmpty()) {
                wb20SyncParam.put("todoDiv2CodeIds", stageTodoDiv2CodeIds);
            }
            wb20LinkResults = wb20Svc.syncApprovalLinesFromAm(wb20SyncParam);
        } else {
            logger.warn("[AM→WB sync] 호출부 스킵: 가드 미통과(erpBizKey empty 또는 wb20Svc null). erpBizKey={}, wb20SvcNull={}",
                    erpBizKey, (wb20Svc == null));
        }

        // P4) 신규 WB20 행의 TODO_KEY를 AM11D01에 백필
        if (wb20LinkResults != null && !wb20LinkResults.isEmpty()) {
            logger.info("[AM→WB sync] P4 백필 시작. 대상 건수={}", wb20LinkResults.size());
            for (Map<String, Object> linkInfo : wb20LinkResults) {
                try {
                    Map<String, Object> backfillParam = new HashMap<>(paramMap);
                    backfillParam.put("docId", docId);
                    backfillParam.put("approverId", linkInfo.get("approverId"));
                    backfillParam.put("lineType", linkInfo.get("lineType"));
                    backfillParam.put("wb20TodoKey", linkInfo.get("wb20TodoKey"));
                    backfillParam.put("wb20CoCd", linkInfo.get("wb20CoCd"));
                    backfillParam.put("wb20TodoNo", linkInfo.get("wb20TodoNo"));
                    backfillParam.put("wb20SanctnSn", linkInfo.get("wb20SanctnSn"));
                    backfillParam.put("wb20Div1CodeId", linkInfo.get("wb20Div1CodeId"));
                    backfillParam.put("wb20Div2CodeId", linkInfo.get("wb20Div2CodeId"));

                    int updateCnt = am11Mapper.updateApprovalLineWb20Link(backfillParam);
                    logger.info("[AM→WB sync] P4 백필 완료. approverId={}, lineType={}, wb20TodoKey={}, updateCnt={}",
                            linkInfo.get("approverId"), linkInfo.get("lineType"), linkInfo.get("wb20TodoKey"), updateCnt);
                } catch (Exception e) {
                    logger.error("[AM→WB sync] P4 백필 오류. approverId={}, lineType={}",
                            linkInfo.get("approverId"), linkInfo.get("lineType"), e);
                    throw new RuntimeException("P4 백필 처리 중 오류 발생: " + e.getMessage(), e);
                }
            }
            logger.info("[AM→WB sync] P4 백필 완료. 처리 건수={}", wb20LinkResults.size());
        }

        // 7. 문서 마스터 현재 결재자 정보 동기화
        if (nextFirstApproverId != null) {
            Map<String, Object> docUpdate = new HashMap<>(paramMap);
            docUpdate.put("nextStatus", docStatus);
            docUpdate.put("currLineSeq", cursorSeq);
            docUpdate.put("currApproverId", nextFirstApproverId);
            docUpdate.put("currApproverNm", nextFirstApproverNm);
            am11Mapper.updateApprovalDocStatus(docUpdate);
        }

        // 8. 변경 후 결재선 조회 및 Snapshot 저장 (실패 시 원자적 롤백 보장)
        if (paramMap.get("docDataJson") != null && paramMap.get("docRenderHtml") != null) {
            am11Mapper.updateApprovalDocContent(paramMap);
        }
        // 원본 재저장 후 자체승인이 복원되면 아래 일반 변경 알림 대신 보정 경로에서 다음 순번에 한 번만 알린다.
        if ("PM51".equals(docLock.get("erpBizType")) || "PM52".equals(docLock.get("erpBizType"))) {
            Map<String, Object> reconciledDoc = new HashMap<>(docLock);
            if (!reconcileBindingCursor(paramMap, reconciledDoc).isEmpty()) {
                nextFirstApproverId = null;
                docStatus = valueOf(reconciledDoc.get("docStatus"));
            }
        }
        List<Map<String, Object>> afterLineList = am11Mapper.selectApprovalLineList(paramMap);
        try {
            String beforeJson = objectMapper.writeValueAsString(beforeLineList);
            String afterJson = objectMapper.writeValueAsString(afterLineList);

            Map<String, Object> histParam = new HashMap<>(paramMap);
            histParam.put("docId", docId);
            histParam.put("chgRsn", ApprovalSecurityUtil.maskSensitiveData(changeReason));
            histParam.put("prevLineJson", beforeJson);
            histParam.put("nextLineJson", afterJson);
            am11Mapper.insertLineChangeHist(histParam);
        } catch (Exception je) {
            logger.error("결재선 변경 스냅샷 생성 실패 (원자적 롤백 트리거): docId={}", docId, je);
            throw new RuntimeException("결재선 변경 스냅샷 생성 실패로 인해 전체 변경 처리가 롤백되었습니다: " + je.getMessage(), je);
        }

        // 9. 결재 행위 이력 및 감사로그 기록 (민감정보 마스킹 적용)
        paramMap.put("actType", "LINE_CHANGE");
        paramMap.put("prevStatus", docStatus);
        paramMap.put("nextStatus", docStatus);
        paramMap.put("actOpinion", "결재선 변경: " + ApprovalSecurityUtil.maskSensitiveData(changeReason));
        am11Mapper.insertApprovalHist(paramMap);
        writeAudit(paramMap, docLock, "LINE_CHANGE", "결재선 변경: " + ApprovalSecurityUtil.maskSensitiveData(changeReason));

        // 10. 변경된 새 결재자에게 알림 큐 적재 및 이벤트 발행
        if (nextFirstApproverId != null) {
            // 결재선 변경으로 순번이 도래한 다음 결재자(병렬 AGREE 및 순번 도래 COOP 포함)에게 알림.
            // 이벤트 경로로 단일화(리스너가 todoNo/결재구분/모바일 해석). 실제 문서제목(DOC_TITLE)·메타데이터 전달.
            Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(paramMap);
            Object nextDiv2CodeId = null;
            for (Map<String, Object> afterLine : afterLineList) {
                if (String.valueOf(cursorSeq).equals(valueOf(afterLine.get("lineSeq")))
                        && !valueOf(afterLine.get("wb20Div2CodeId")).isEmpty()) {
                    nextDiv2CodeId = afterLine.get("wb20Div2CodeId");
                    break;
                }
            }
            if (nextDiv2CodeId == null) {
                for (Map<String, Object> afterLine : afterLineList) {
                    if (!valueOf(afterLine.get("wb20Div2CodeId")).isEmpty()
                            && !isRefLineType(lineTypeOf(afterLine))) {
                        nextDiv2CodeId = afterLine.get("wb20Div2CodeId");
                        break;
                    }
                }
            }
            copyApprovalNotificationMetadata(paramMap, docLock, docInfo, nextDiv2CodeId);
            String draUserNm = docInfo != null ? valueOf(docInfo.get("draUserNm")) : "";

            for (Map<String, Object> afterLine : afterLineList) {
                if (!"PENDING".equals(afterLine.get("lineStatus"))) continue;
                String aId = valueOf(afterLine.get("approverId"));
                if (aId.isEmpty() || nextFirstApproverId.equals(aId)) continue;
                String aType = lineTypeOf(afterLine);
                if (!("COOP".equals(aType) || "APPR".equals(aType) || "AGREE".equals(aType))) continue;
                boolean isCoopLine = "COOP".equals(aType);
                Map<String, Object> lineSource = new HashMap<>(paramMap);
                if (afterLine.get("wb20TodoNo") != null) lineSource.put("wb20TodoNo", afterLine.get("wb20TodoNo"));
                if (afterLine.get("wb20Div2CodeId") != null) lineSource.put("todoDiv2CodeId", afterLine.get("wb20Div2CodeId"));
                Map<String, Object> notifParam = new HashMap<>();
                notifParam.put("docId", docId);
                notifParam.put("eventType", "APPROVE_NEXT");
                notifParam.put("receiverId", aId);
                notifParam.put("receiverNm", afterLine.get("approverNm"));
                notifParam.put("notifChannel", "KAKAO");
                notifParam.put("notifTitle", isCoopLine
                        ? "[" + docLock.get("docNo") + "] 협조 요청 문서가 도착했습니다"
                        : "[" + docLock.get("docNo") + "] 결재 대기 문서가 도착했습니다");
                notifParam.put("notifMsg", isCoopLine
                        ? "협조(의견) 요청이 도착했습니다. 문서를 확인하여 협조 의견을 등록해 주십시오."
                        : "결재 순번이 도래하였습니다. 문서를 확인하십시오.");
                enqueueApprovalNotification(notifParam, lineSource);
            }

            eventPublisher.publishEvent(new ApprovalEvent(
                "APPROVE_NEXT", docId, (String) docLock.get("docNo"), (String) docLock.get("docTitle"),
                draUserId, draUserNm, nextFirstApproverId, nextFirstApproverNm, paramMap
            ));
        }

        resultMap.put("docId", docId);
        resultMap.put("resultCode", "200");
        resultMap.put("resultMessage", "결재선이 성공적으로 변경되었습니다.");
        return resultMap;
    }
    private void executeLinkedWb20Approval(Map<String, Object> docLock, Map<String, Object> amLine, String approverId,
            int amLineSeq, String userId, String apprOpinion, Map<String, String> extra) {
        String erpBizKey = docLock.get("erpBizKey") == null ? null : String.valueOf(docLock.get("erpBizKey")).trim();
        if (erpBizKey == null || erpBizKey.isEmpty() || wb20Svc == null || amLine == null) return;

        // 1. WB20 결재행 식별 기준: TODO_DIV1_CODE_ID + TODO_DIV2_CODE_ID + TODO_ID + TODO_NO (+ CR02만 ETC_FIELD2=histNo).
        //    TODO_KEY는 수정 시 바뀔 수 있어 고유키로 쓰지 않는다(AM에 보관된 wb20TodoKey는 stale할 수 있음).
        //    SANCTN_SN도 일반/관리부서가 각각 1부터 재시작하므로 단독 매칭하지 않는다.
        String todoNo = valueOf(amLine.get("wb20TodoNo"));
        if (todoNo.isEmpty()) todoNo = erpBizKey;
        String div1CodeId = valueOf(amLine.get("wb20Div1CodeId"));
        String div2CodeId = resolveLinkedWb20Div2CodeId(docLock, amLine);

        Map<String, String> findParam = new HashMap<>();
        findParam.put("todoNo", todoNo);
        if (!div2CodeId.isEmpty()) findParam.put("todoDiv2CodeId", div2CodeId);
        // ETC_FIELD2(차수)는 CR02에서만 사용되므로 CR02 문서일 때만 histNo로 한정한다.
        String histNo = valueOf(docLock.get("histNo"));
        if ("CR02".equals(valueOf(docLock.get("erpBizType"))) && !histNo.isEmpty()) {
            findParam.put("histNo", histNo);
        }

        List<Map<String, String>> wb20Lines = wb20Svc.selectGetApprovalList(findParam);
        if (wb20Lines == null || wb20Lines.isEmpty()) {
            throw new IllegalStateException("연결된 WB20 결재행을 찾을 수 없습니다. (TODO_NO=" + todoNo + "). 결재를 롤백합니다.");
        }

        // 결재자(원결재자 → 대결자 순)로 DIV1/DIV2가 일치하는 미승인 행을 찾는다.
        Map<String, String> targetLine = null;
        String[] candidateIds = (approverId != null && !approverId.equalsIgnoreCase(userId))
                ? new String[] { approverId, userId } : new String[] { userId };
        for (String candidateId : candidateIds) {
            if (candidateId == null) continue;
            for (Map<String, String> row : wb20Lines) {
                if (!candidateId.equalsIgnoreCase(valueOf(row.get("todoId")))) continue;
                if (!div1CodeId.isEmpty() && !div1CodeId.equals(valueOf(row.get("todoDiv1CodeId")))) continue;
                if (!div2CodeId.isEmpty() && !div2CodeId.equals(valueOf(row.get("todoDiv2CodeId")))) continue;
                if ("Y".equals(row.get("sanctnSttus"))) continue;
                targetLine = row;
                break;
            }
            if (targetLine != null) break;
        }
        if (targetLine == null) {
            throw new IllegalStateException("연결된 WB20 결재행을 찾을 수 없습니다. (TODO_NO=" + todoNo
                    + ", DIV2=" + div2CodeId + ", 결재자=" + approverId + "). 결재를 롤백합니다.");
        }

        // 협조(COOP)는 비구속 의견 확인이므로 WB20 해당 행만 완료 기록하고 업무 상태 전진/검증은 실행하지 않는다.
        if ("COOP".equals(lineTypeOf(amLine))) {
            Map<String, Object> coopParam = new HashMap<>();
            coopParam.put("todoKey", targetLine.get("todoKey"));
            coopParam.put("sanctnSn", targetLine.get("sanctnSn"));
            coopParam.put("todoDiv1CodeId", targetLine.get("todoDiv1CodeId"));
            coopParam.put("todoDiv2CodeId", targetLine.get("todoDiv2CodeId"));
            coopParam.put("todoCfOpn", apprOpinion);
            coopParam.put("userId", userId);
            coopParam.put("pgmId", "AM1201M01");
            int updated = am11Mapper.updateWb20CoopLineConfirmed(coopParam);
            if (updated < 1) {
                throw new IllegalStateException("WB20 협조 결재행을 완료 처리하지 못했습니다. 결재를 롤백합니다.");
            }
            return;
        }

        // 4. WB20 승인 실행
        Map<String, String> approvalParam = new HashMap<>();
        for (Map.Entry<String, ?> entry : targetLine.entrySet()) {
            if (entry.getValue() != null) {
                approvalParam.put(entry.getKey(), String.valueOf(entry.getValue()));
            }
        }
        approvalParam.put("userId", userId);
        approvalParam.put("todoCfOpn", apprOpinion);
        approvalParam.put("pgmId", "AM1201M01");
        approvalParam.put("amLinkedApproval", "Y");
        applyBizApprovalExtra(docLock, approvalParam, userId, extra);
        persistBizCoachingOnApproval(docLock, userId, extra);

        Map<String, String> approvalResult = wb20Svc.insertApprovalLine(approvalParam);
        int approvalResultCount = 0;
        try {
            Object cntObj = approvalResult != null
                    ? (approvalResult.get("resultCount") != null ? approvalResult.get("resultCount") : approvalResult.get("RESULT_COUNT"))
                    : null;
            approvalResultCount = cntObj == null ? 0 : Integer.parseInt(String.valueOf(cntObj));
        } catch (Exception e) {
            approvalResultCount = 0;
        }
        if (approvalResultCount < 1) {
            throw new IllegalStateException("WB20 기존 결재 API가 결재행을 완료 처리하지 못했습니다. 결재를 롤백합니다.");
        }
    }

    private String resolveLinkedWb20Div2CodeId(Map<String, Object> docLock, Map<String, Object> amLine) {
        String div2CodeId = amLine == null ? "" : valueOf(amLine.get("wb20Div2CodeId"));
        if (!div2CodeId.isEmpty()) {
            return div2CodeId;
        }
        if (docLock == null || docLock.get("docId") == null) {
            return "";
        }
        Map<String, Object> query = new HashMap<>();
        query.put("docId", docLock.get("docId"));
        List<Map<String, Object>> lines = am11Mapper.selectApprovalLineList(query);
        if (lines != null) {
            for (Map<String, Object> line : lines) {
                if ("TODODIV10".equals(valueOf(line.get("wb20Div1CodeId")))) continue;
                String candidate = valueOf(line.get("wb20Div2CodeId"));
                if (!candidate.isEmpty()) {
                    return candidate;
                }
            }
        }
        return "";
    }

    /** 업무별 승인 추가값 수집 및 WB24/QM01 평가팀장 투입시간·소요일수 검증. */
    private Map<String, String> buildBizApprovalExtra(Map<String, Object> docLock, Map<String, Object> actingLine,
            String userId, Map<String, Object> paramMap) {
        Map<String, String> extra = new HashMap<>();
        // Object rawActMh = paramMap.get("actMh");
        // if (rawActMh == null || valueOf(rawActMh).isEmpty()) {
        //     rawActMh = paramMap.get("etcField1");
        // }
        // String wb24ActMh = resolveWb24ActMh(docLock, actingLine, userId, rawActMh);
        // if (wb24ActMh != null) {
        //     extra.put("actMh", wb24ActMh);
        // }
        Object rawActHr = paramMap.get("actHr");
        Object rawActDay = paramMap.get("actDay");
        String wb24ActHr = resolveWb24ActHr(docLock, actingLine, userId, rawActHr);
        String wb24ActDay = resolveWb24ActDay(docLock, actingLine, userId, rawActDay);
        if (wb24ActHr != null) {
            extra.put("actHr", wb24ActHr);
        }
        if (wb24ActDay != null) {
            extra.put("actDay", wb24ActDay);
        }
        String erpBizType = valueOf(docLock.get("erpBizType"));
        if ("WB24".equals(erpBizType)) {
            String actDngEval = valueOf(paramMap.get("actDngEval"));
            if (!actDngEval.isEmpty()) {
                extra.put("actDngEval", actDngEval);
            }
        } else if ("QM01".equals(erpBizType)) {
            // String actMh = valueOf(rawActMh).replace(",", "");
            // if (!actMh.isEmpty()) {
            //     extra.put("actMh", actMh);
            // }
            String actHr = valueOf(rawActHr).replace(",", "").trim();
            if (!actHr.isEmpty() && !extra.containsKey("actHr")) {
                extra.put("actHr", actHr);
            }
            String actDay = valueOf(rawActDay).replace(",", "").trim();
            if (!actDay.isEmpty() && !extra.containsKey("actDay")) {
                extra.put("actDay", actDay);
            }
            String sameTimeResultChk = valueOf(paramMap.get("sameTimeResultChk"));
            if (!sameTimeResultChk.isEmpty()) {
                extra.put("sameTimeResultChk", sameTimeResultChk);
            }
            String actTeamManager = valueOf(paramMap.get("actTeamManager"));
            if (!actTeamManager.isEmpty()) {
                extra.put("actTeamManager", actTeamManager);
            }
            String deptId = valueOf(paramMap.get("deptId"));
            if (!deptId.isEmpty()) {
                extra.put("deptId", deptId);
            }
        }
        if ("WB24".equals(erpBizType) || "QM01".equals(erpBizType)) {
            validateAndCollectBizCoachingExtra(docLock, actingLine, paramMap, extra);
        }
        return extra;
    }

    /** WB24/QM01 담당팀장 투입시간 검증(소수 허용, 0 ~ 1200). 본인 팀장 결재 행이면 정규화된 값을, 대상이 아니면 null을 반환한다. */
    private String resolveWb24ActHr(Map<String, Object> docLock, Map<String, Object> amLine, String userId, Object rawActHr) {
        if (findWb24TeamManagerRow(docLock, amLine, userId) == null) {
            return null;
        }
        String value = rawActHr == null ? "" : String.valueOf(rawActHr).replace(",", "").trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("팀장은 투입시간을 입력해야 결재를 처리할 수 있습니다.");
        }
        BigDecimal actHr;
        try {
            actHr = new BigDecimal(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("투입시간은 숫자로 입력해주세요.");
        }
        if (actHr.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("투입시간은 0 이상으로 입력해주세요.");
        }
        if (actHr.compareTo(new BigDecimal("1200")) > 0) {
            throw new IllegalArgumentException("투입시간은 1200 이하로 입력해주세요.");
        }
        return actHr.stripTrailingZeros().toPlainString();
    }

    /** WB24/QM01 담당팀장 소요일수 검증(정수만 허용, 0 ~ 150). 본인 팀장 결재 행이면 정규화된 값을, 대상이 아니면 null을 반환한다. */
    private String resolveWb24ActDay(Map<String, Object> docLock, Map<String, Object> amLine, String userId, Object rawActDay) {
        if (findWb24TeamManagerRow(docLock, amLine, userId) == null) {
            return null;
        }
        String value = rawActDay == null ? "" : String.valueOf(rawActDay).replace(",", "").trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("팀장은 소요일수를 입력해야 결재를 처리할 수 있습니다.");
        }
        if (!value.matches("^[0-9]+$")) {
            throw new IllegalArgumentException("소요일수는 0 이상의 정수로 입력해주세요.");
        }
        int actDay;
        try {
            actDay = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("소요일수는 0 이상의 정수로 입력해주세요.");
        }
        if (actDay < 0) {
            throw new IllegalArgumentException("소요일수는 0 이상으로 입력해주세요.");
        }
        if (actDay > 150) {
            throw new IllegalArgumentException("소요일수는 150 이하로 입력해주세요.");
        }
        return String.valueOf(actDay);
    }

    /** 업무별 승인 추가값 중계 지점. */
    private void applyBizApprovalExtra(Map<String, Object> docLock, Map<String, String> approvalParam, String userId, Map<String, String> extra) {
        Map<String, String> bizExtra = extra == null ? new HashMap<>() : extra;
        String erpBizType = valueOf(docLock.get("erpBizType"));
        if ("WB24".equals(erpBizType)) {
            applyWb24ApprovalExtra(docLock, approvalParam, userId, bizExtra);
        } else if ("QM01".equals(erpBizType)) {
            applyQm01ApprovalExtra(approvalParam, userId, bizExtra);
        }
    }

    private void applyWb24ApprovalExtra(Map<String, Object> docLock, Map<String, String> approvalParam, String userId, Map<String, String> extra) {
        if (approvalParam.get("issNo") == null || approvalParam.get("issNo").trim().isEmpty()) {
            String issNo = valueOf(docLock.get("erpBizKey"));
            if (issNo.isEmpty()) {
                issNo = valueOf(approvalParam.get("todoNo"));
            }
            if (!issNo.isEmpty()) {
                approvalParam.put("issNo", issNo);
            }
        }
        // String stored = approvalParam.get("actMh");
        // if (stored != null) {
        //     approvalParam.put("etcField1", stored);
        // }
        String actDngEval = extra.get("actDngEval");
        if (actDngEval != null && !actDngEval.isEmpty()) {
            approvalParam.put("actDngEval", actDngEval);
        }
        String actHr = extra.get("actHr");
        String actDay = extra.get("actDay");
        if (actHr == null && actDay == null) {
            return;
        }
        if (actHr != null) {
            approvalParam.put("actHr", actHr);
        }
        if (actDay != null) {
            approvalParam.put("actDay", actDay);
        }
        approvalParam.put("deptId", wb24ActorDeptId(userId));
    }

    private void applyQm01ApprovalExtra(Map<String, String> approvalParam, String userId, Map<String, String> extra) {
        // String stored = approvalParam.get("actMh");
        // if (stored != null) {
        //     approvalParam.put("etcField1", stored);
        // }
        String actHr = extra.get("actHr");
        if (actHr != null && !actHr.isEmpty()) {
            approvalParam.put("actHr", actHr);
        }
        String actDay = extra.get("actDay");
        if (actDay != null && !actDay.isEmpty()) {
            approvalParam.put("actDay", actDay);
        }
        String effectiveActHr = approvalParam.get("actHr");
        String effectiveActDay = approvalParam.get("actDay");
        boolean hasTeamEffort = (effectiveActHr != null && !effectiveActHr.trim().isEmpty())
                || (effectiveActDay != null && !effectiveActDay.trim().isEmpty());
        if (hasTeamEffort) {
            String sameTimeResultChk = extra.get("sameTimeResultChk");
            if (sameTimeResultChk == null || sameTimeResultChk.isEmpty()) {
                sameTimeResultChk = approvalParam.get("sameTimeResult");
            }
            if (sameTimeResultChk != null && !sameTimeResultChk.isEmpty()) {
                approvalParam.put("sameTimeResultChk", sameTimeResultChk);
            }
        }
        String actTeamManager = extra.get("actTeamManager");
        if (actTeamManager == null || actTeamManager.isEmpty()) {
            actTeamManager = approvalParam.get("teamManager");
        }
        if (actTeamManager == null || actTeamManager.isEmpty()) {
            actTeamManager = approvalParam.get("deptTeamManager");
        }
        if ((actTeamManager == null || actTeamManager.isEmpty()) && hasTeamEffort) {
            actTeamManager = "TEAM01";
        }
        if (actTeamManager != null && !actTeamManager.isEmpty()) {
            approvalParam.put("actTeamManager", actTeamManager);
        }
        String deptId = extra.get("deptId");
        if (deptId == null || deptId.isEmpty()) {
            deptId = wb24ActorDeptId(userId);
        } else {
            deptId = normalizeActMhDeptPrefix(deptId);
        }
        if (deptId != null && !deptId.isEmpty()) {
            approvalParam.put("deptId", deptId);
        }
        // WB20SvcImpl(TODODIV2030)은 workRptNo/issNo가 있을 때만 TB_QM01P01 팀 투입시간/소요일수(SALE/DSGN/MATR/PROD_TEAM_HR/DAY)를 갱신한다.
        // selectGetApprovalList에는 workRptNo가 포함되지 않으므로 QM01 원천 요청서에서 보강한다.
        if (hasTeamEffort
                && valueOf(approvalParam.get("workRptNo")).isEmpty()
                && valueOf(approvalParam.get("issNo")).isEmpty()
                && qm01Mapper != null) {
            String todoNo = valueOf(approvalParam.get("todoNo"));
            if (todoNo.isEmpty()) {
                todoNo = valueOf(approvalParam.get("reqNo"));
            }
            String reqNo = (todoNo.startsWith("RES") && todoNo.length() >= 10)
                    ? "REQ" + todoNo.substring(3, 10) : todoNo;
            if (!reqNo.isEmpty()) {
                Map<String, String> reqParam = new HashMap<>();
                reqParam.put("reqNo", reqNo);
                reqParam.put("onlyLgistQM", "N");
                Map<String, String> reqInfo = qm01Mapper.selectQtyReqInfo(reqParam);
                String workRptNo = reqInfo == null ? "" : valueOf(reqInfo.get("workRptNo"));
                if (!workRptNo.isEmpty()) {
                    approvalParam.put("workRptNo", workRptNo);
                    approvalParam.put("issNo", workRptNo);
                }
            }
        }
    }

    /** 반려·전결 알림 이벤트 발행 전 docLock/docInfo의 업무 메타데이터를 보강한다. */
    private void copyApprovalNotificationMetadata(Map<String, Object> paramMap, Map<String, Object> docLock,
            Map<String, Object> docInfo, Object div2CodeObj) {
        if (docLock != null) {
            if (valueOf(paramMap.get("todoNo")).isEmpty() && docLock.get("erpBizKey") != null) {
                paramMap.put("todoNo", valueOf(docLock.get("erpBizKey")));
            }
            if (valueOf(paramMap.get("erpBizKey")).isEmpty() && docLock.get("erpBizKey") != null) {
                paramMap.put("erpBizKey", docLock.get("erpBizKey"));
            }
            if (valueOf(paramMap.get("erpBizType")).isEmpty() && docLock.get("erpBizType") != null) {
                paramMap.put("erpBizType", docLock.get("erpBizType"));
            }
            if (valueOf(paramMap.get("coCd")).isEmpty() && docLock.get("coCd") != null) {
                paramMap.put("coCd", docLock.get("coCd"));
            }
        }
        if (valueOf(paramMap.get("todoDiv2CodeId")).isEmpty() && div2CodeObj != null && !valueOf(div2CodeObj).isEmpty()) {
            paramMap.put("todoDiv2CodeId", valueOf(div2CodeObj));
        }
        if (docInfo != null) {
            normalizeClobValues(docInfo);
            if (valueOf(paramMap.get("docDataJson")).isEmpty() && docInfo.get("docDataJson") != null) {
                paramMap.put("docDataJson", docInfo.get("docDataJson"));
            }
            if (valueOf(paramMap.get("docTitle")).isEmpty() && docInfo.get("docTitle") != null) {
                paramMap.put("docTitle", docInfo.get("docTitle"));
            }
        }
    }

    /** WB24/QM01 처럼 한 TODO_NO 아래 복수 결재단계가 공존하는 업무는 현재 AM 문서의 div2(+짝 공유 div2)로 WB20 역동기화 범위를 한정한다. */
    private String resolveStageTodoDiv2CodeIds(Map<String, Object> paramMap, Map<String, Object> docLock,
            List<Map<String, Object>> beforeLineList, List<Map<String, Object>> newLines) {
        String explicit = valueOf(paramMap.get("todoDiv2CodeIds"));
        if (!explicit.isEmpty()) {
            return explicit;
        }
        String erpBizType = valueOf(docLock.get("erpBizType"));
        if (!"WB24".equals(erpBizType) && !"QM01".equals(erpBizType)) {
            return "";
        }
        Set<String> div2Set = new java.util.LinkedHashSet<>();
        if (beforeLineList != null) {
            for (Map<String, Object> line : beforeLineList) {
                String d2 = valueOf(line.get("wb20Div2CodeId"));
                if (!d2.isEmpty()) div2Set.add(d2);
            }
        }
        if (newLines != null) {
            for (Map<String, Object> line : newLines) {
                String d2 = valueOf(line.get("wb20Div2CodeId"));
                if (!d2.isEmpty()) div2Set.add(d2);
            }
        }
        if (div2Set.contains("TODODIV2060")) div2Set.add("TODODIV1030");
        if (div2Set.contains("TODODIV2090")) div2Set.add("TODODIV1090");
        if (div2Set.contains("TODODIV2020")) div2Set.add("TODODIV1040");
        if (div2Set.contains("TODODIV2030")) div2Set.add("TODODIV1050");
        return String.join(",", div2Set);
    }

    /** 투입공수 입력 대상 WB20 결재행(WB24 조치 또는 QM01 일괄등록·결과, 비협조/비참조). 해당하지 않으면 null. */
    private Map<String, String> findWb24TeamManagerRow(Map<String, Object> docLock, Map<String, Object> amLine, String userId) {
        if (amLine == null || userId == null || docLock == null) {
            return null;
        }
        String lType = lineTypeOf(amLine);
        if ("COOP".equals(lType) || "REF".equals(lType) || "REFERENCE".equals(lType)) {
            return null;
        }
        String erpBizType = valueOf(docLock.get("erpBizType"));
        String div2 = resolveLinkedWb20Div2CodeId(docLock, amLine);
        boolean wb24Target = "WB24".equals(erpBizType) && "TODODIV2090".equals(div2);
        boolean qm01Target = "QM01".equals(erpBizType) && ("TODODIV2020".equals(div2) || "TODODIV2030".equals(div2));
        if (!wb24Target && !qm01Target) {
            return null;
        }
        String todoNo = valueOf(amLine.get("wb20TodoNo"));
        if (todoNo.isEmpty()) {
            todoNo = valueOf(docLock.get("erpBizKey"));
        }
        if (todoNo.isEmpty()) {
            return null;
        }
        Map<String, String> query = new HashMap<>();
        query.put("todoNo", todoNo);
        query.put("todoDiv2CodeId", div2);
        String coCd = valueOf(docLock.get("coCd"));
        if (!coCd.isEmpty()) {
            query.put("coCd", coCd);
        }
        List<Map<String, String>> wbLines = wb20Svc.selectGetApprovalList(query);
        String approverId = valueOf(amLine.get("approverId"));
        Map<String, String> matchedRow = findPendingWb20Row(wbLines, userId, approverId, div2, qm01Target);
        if (matchedRow == null) {
            // wb20.xml MAX(CREAT_DTTM) 조건으로 동일 TODO_NO 내 다른 초에 insert된 행이 누락된 경우 todoKey로 재조회
            String wb20TodoKey = valueOf(amLine.get("wb20TodoKey"));
            if (!wb20TodoKey.isEmpty()) {
                Map<String, String> keyQuery = new HashMap<>();
                keyQuery.put("todoKey", wb20TodoKey);
                matchedRow = findPendingWb20Row(wb20Svc.selectGetApprovalList(keyQuery), userId, approverId, div2, qm01Target);
            }
        }
        if (matchedRow != null) {
            return isWb24TeamManagerRow(matchedRow, userId) ? matchedRow : null;
        }
        return null;
    }

    private Map<String, String> findPendingWb20Row(List<Map<String, String>> wbLines,
            String userId, String approverId, String div2, boolean qm01Target) {
        if (wbLines == null) {
            return null;
        }
        for (Map<String, String> row : wbLines) {
            String rowTodoId = valueOf(row.get("todoId"));
            if ((userId.equalsIgnoreCase(rowTodoId) || (!approverId.isEmpty() && approverId.equalsIgnoreCase(rowTodoId)))
                    && !"Y".equals(row.get("sanctnSttus"))) {
                if (qm01Target) {
                    if ("TODODIV2020".equals(div2) && !"Y".equalsIgnoreCase(valueOf(row.get("sameTimeResult")))) {
                        continue;
                    }
                    if (isNormalOrderPartCd(valueOf(row.get("partCd")))) {
                        continue;
                    }
                }
                return row;
            }
        }
        return null;
    }

    private static boolean isNormalOrderPartCd(String partCd) {
        return "COBTP00".equals(partCd) || "COBTP01".equals(partCd)
                || "COBTP04".equals(partCd) || "COBTP06".equals(partCd)
                || "COBTP08".equals(partCd) || "COBTP09".equals(partCd);
    }

    private boolean isWb24TeamManagerRow(Map<String, String> row, String userId) {
        Map<String, Object> org = am11Mapper.selectUserOrgSnapshot(userId);
        String teamManager = valueOf(row.get("teamManager"));
        String orgTeamManager = org == null ? "" : valueOf(org.get("teamManager"));
        boolean manager = "TEAM01".equals(valueOf(row.get("deptTeamManager")))
                || "TEAM01".equals(orgTeamManager) || "Y".equalsIgnoreCase(orgTeamManager)
                || "평가".equals(teamManager) || "Y".equals(teamManager);
        if (!manager) {
            return false;
        }
        String deptId = wb24ActorDeptId(org);
        return isActMhTargetDeptPrefix(deptId);
    }

    private static boolean isActMhTargetDeptPrefix(String deptId) {
        return "GUN30".equals(deptId) || "GUN40".equals(deptId) || "TRN50".equals(deptId)
                || "GUN60".equals(deptId) || "GUN70".equals(deptId);
    }

    private static String normalizeActMhDeptPrefix(String rawDeptId) {
        String trimmed = rawDeptId == null ? "" : rawDeptId.trim();
        String prefix = trimmed.length() >= 5 ? trimmed.substring(0, 5) : trimmed;
        if ("TRN30".equals(prefix) || "GUN50".equals(prefix)) {
            return "TRN50";
        }
        return prefix;
    }

    /** 결재자 실제 부서(서버 재조회, 앞 5자리). DEPT_ID 미해당 시 VIEW_DEPT_ID 및 조직 매핑(TRN30/GUN50->TRN50)을 반영하며 GUN80은 투입공수 대상에서 제외한다. */
    private String wb24ActorDeptId(String userId) {
        return wb24ActorDeptId(am11Mapper.selectUserOrgSnapshot(userId));
    }

    private String wb24ActorDeptId(Map<String, Object> org) {
        if (org == null) {
            return "";
        }
        String rawDept = valueOf(org.get("deptId"));
        String rawPrefix = rawDept.length() >= 5 ? rawDept.substring(0, 5) : rawDept;
        if ("GUN80".equals(rawPrefix)) {
            return rawPrefix;
        }
        if (isActMhTargetDeptPrefix(rawPrefix)) {
            return rawPrefix;
        }
        String viewDept = valueOf(org.get("viewDeptId"));
        String viewPrefix = viewDept.length() >= 5 ? viewDept.substring(0, 5) : viewDept;
        if (isActMhTargetDeptPrefix(viewPrefix)) {
            return viewPrefix;
        }
        String normDept = normalizeActMhDeptPrefix(rawPrefix);
        if (isActMhTargetDeptPrefix(normDept)) {
            return normDept;
        }
        String normView = normalizeActMhDeptPrefix(viewPrefix);
        if (isActMhTargetDeptPrefix(normView)) {
            return normView;
        }
        return !rawPrefix.isEmpty() ? rawPrefix : viewPrefix;
    }

    /** 문서 상세용: 조회자(대결자 포함)가 현재 PENDING 구속 결재자이고 투입공수 입력 대상(WB24/QM01)이면 해당 WB20 행 반환. */
    private Map<String, String> findActMhRequiredRow(Map<String, Object> docInfo, List<Map<String, Object>> lineList, String userId) {
        if (lineList == null || userId == null) {
            return null;
        }
        Map<String, Object> actingLine = findActingNonCoopPendingLine(lineList, userId);
        if (actingLine != null) {
            try {
                Map<String, String> matched = findWb24TeamManagerRow(docInfo, actingLine, userId);
                if (matched != null) {
                    return matched;
                }
            } catch (Exception e) {
                logger.warn("투입공수 입력 대상 판정 실패(N 처리): docId={}", docInfo.get("docId"), e);
                return null;
            }
        }
        for (Map<String, Object> line : lineList) {
            String lType = lineTypeOf(line);
            if ("COOP".equals(lType) || "REF".equals(lType) || "REFERENCE".equals(lType) || "NOTIFY".equals(lType) || "DRAFT".equals(lType)) {
                continue;
            }
            if ("PENDING".equals(line.get("lineStatus"))
                    && (userId.equalsIgnoreCase(valueOf(line.get("approverId"))) || userId.equalsIgnoreCase(valueOf(line.get("actualUserId"))))) {
                try {
                    Map<String, String> matched = findWb24TeamManagerRow(docInfo, line, userId);
                    if (matched != null) {
                        return matched;
                    }
                } catch (Exception e) {
                    logger.warn("투입공수 입력 대상 판정 실패(N 처리): docId={}", docInfo.get("docId"), e);
                    return null;
                }
            }
        }
        return null;
    }

    @Override
    public String selectDocIdByBizKey(Map<String, Object> paramMap) {
        if (paramMap == null || paramMap.isEmpty()) {
            return null;
        }
        return am11Mapper.selectDocIdByBizKey(paramMap);
    }

    @Override
    public java.util.List<Map<String, Object>> selectCr02DocsForRerender() {
        return am11Mapper.selectCr02DocsForRerender();
    }

    @Override
    public int updateDocRenderHtmlById(Map<String, Object> paramMap) {
        if (paramMap == null || paramMap.isEmpty()) {
            return 0;
        }
        return am11Mapper.updateDocRenderHtmlById(paramMap);
    }

    @Override
    public int updateApprovalDocContent(Map<String, Object> paramMap) {
        return am11Mapper.updateApprovalDocContent(paramMap);
    }

    @Override
    public Map<String, Object> saveBizCoachingComment(Map<String, Object> paramMap) {
        Map<String, Object> resultMap = new HashMap<>();
        String docId = valueOf(paramMap.get("docId"));
        String userId = valueOf(paramMap.get("userId"));
        String pgmId = valueOf(paramMap.get("pgmId"));
        if (pgmId.isEmpty()) {
            pgmId = "AM1201M01";
        }
        if (docId.isEmpty() || userId.isEmpty()) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "필수 파라미터가 누락되었습니다.");
            return resultMap;
        }

        Map<String, Object> docLock;
        try {
            docLock = am11Mapper.selectApprovalDocForUpdate(paramMap);
        } catch (Exception e) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 다른 사용자에 의해 결재 처리 중인 문서입니다. 잠시 후 다시 확인하십시오.");
            return resultMap;
        }
        if (docLock == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "결재 대상 문서를 찾을 수 없습니다.");
            return resultMap;
        }
        docLock = new HashMap<>(docLock);
        String docStatus = valueOf(docLock.get("docStatus"));
        if (!("REQUEST".equals(docStatus) || "PROGRESS".equals(docStatus) || "POST_PROGRESS".equals(docStatus))) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "진행 중인 결재 문서만 수정할 수 있습니다.");
            return resultMap;
        }
        String erpBizType = valueOf(docLock.get("erpBizType"));
        if (!("QM01".equals(erpBizType) || "WB24".equals(erpBizType))) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "원인/결과/근본원인 수정 대상 업무가 아닙니다.");
            return resultMap;
        }

        List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(paramMap);
        Map<String, Object> actingLine = findActingNonCoopPendingLine(lineList, userId);
        if (actingLine == null || findTeamManagerEvalWb20Row(docLock, actingLine) == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "현재 결재 차례인 평가팀장(또는 대결자)만 내용을 수정할 수 있습니다.");
            return resultMap;
        }

        Map<String, Object> ctx = loadBizCoachingContext(docLock, actingLine);
        if (ctx == null) {
            resultMap.put("resultCode", "500");
            resultMap.put("resultMessage", "연계된 원천 자료를 찾을 수 없습니다.");
            return resultMap;
        }

        String measRst = valueOfRaw(paramMap.get("measRst"));
        String actCnts = valueOfRaw(paramMap.get("actCnts"));
        String fdmtSolutCd = valueOf(paramMap.get("fdmtSolutCd"));
        String fdmtSolutCnt = valueOfRaw(paramMap.get("fdmtSolutCnt")).trim();
        if ("Y".equals(ctx.get("rootCauseRequired"))) {
            if (fdmtSolutCd.isEmpty()) {
                resultMap.put("resultCode", "500");
                resultMap.put("resultMessage", "근본원인을 선택해주세요.");
                return resultMap;
            }
            if (fdmtSolutCnt.isEmpty()) {
                resultMap.put("resultCode", "500");
                resultMap.put("resultMessage", "근본예방대책을 입력해주세요.");
                return resultMap;
            }
        }

        updateBizCoachingSourceTable(ctx, measRst, actCnts, fdmtSolutCd, fdmtSolutCnt, userId, pgmId);
        String renderedHtml = rerenderBizDocHtml(docId, ctx, userId, pgmId);

        Map<String, Object> refreshedCtx = loadBizCoachingContext(docLock, actingLine);
        resultMap.put("resultCode", "200");
        resultMap.put("resultMessage", "저장되었습니다.");
        resultMap.put("docRenderHtml", renderedHtml);
        resultMap.put("bizCoachingData", refreshedCtx != null ? refreshedCtx.get("data") : Collections.emptyMap());
        return resultMap;
    }

    private void enrichBizCoachingEditInfo(Map<String, Object> docInfo, List<Map<String, Object>> lineList, String userId) {
        docInfo.put("bizCoachingEditable", "N");
        docInfo.put("bizRootCauseRequired", "N");
        String docStatus = valueOf(docInfo.get("docStatus"));
        if (!("REQUEST".equals(docStatus) || "PROGRESS".equals(docStatus) || "POST_PROGRESS".equals(docStatus))) {
            return;
        }
        Map<String, Object> actingLine = findActingNonCoopPendingLine(lineList, userId);
        if (actingLine == null) {
            return;
        }
        if (findTeamManagerEvalWb20Row(docInfo, actingLine) == null) {
            return;
        }
        Map<String, Object> ctx = loadBizCoachingContext(docInfo, actingLine);
        if (ctx == null) {
            return;
        }
        docInfo.put("bizCoachingEditable", "Y");
        docInfo.put("bizCoachingBizType", valueOf(docInfo.get("erpBizType")));
        docInfo.put("bizRootCauseRequired", ctx.get("rootCauseRequired"));
        docInfo.put("bizCoachingData", ctx.get("data"));
    }

    private Map<String, Object> findActingNonCoopPendingLine(List<Map<String, Object>> lineList, String userId) {
        if (lineList == null || userId == null || userId.trim().isEmpty()) {
            return null;
        }
        for (Map<String, Object> line : lineList) {
            String lType = lineTypeOf(line);
            if ("COOP".equals(lType) || "REF".equals(lType) || "REFERENCE".equals(lType)) {
                continue;
            }
            if ("PENDING".equals(line.get("lineStatus")) && userId.equals(valueOf(line.get("approverId")))) {
                return line;
            }
        }
        for (Map<String, Object> line : lineList) {
            String lType = lineTypeOf(line);
            if ("COOP".equals(lType) || "REF".equals(lType) || "REFERENCE".equals(lType)) {
                continue;
            }
            if ("PENDING".equals(line.get("lineStatus"))) {
                String approverId = valueOf(line.get("approverId"));
                Map<String, Object> delegParam = new HashMap<>();
                delegParam.put("originUserId", approverId);
                delegParam.put("delegateUserId", userId);
                if (am11Mapper.selectActiveDelegation(delegParam) != null) {
                    return line;
                }
            }
        }
        return null;
    }

    private Map<String, String> findTeamManagerEvalWb20Row(Map<String, Object> docInfo, Map<String, Object> amLine) {
        if (docInfo == null || amLine == null || wb20Svc == null) {
            return null;
        }
        String erpBizType = valueOf(docInfo.get("erpBizType"));
        if (!("QM01".equals(erpBizType) || "WB24".equals(erpBizType))) {
            return null;
        }
        String div2 = valueOf(amLine.get("wb20Div2CodeId"));
        if (!("TODODIV2020".equals(div2) || "TODODIV2030".equals(div2) || "TODODIV2090".equals(div2))) {
            return null;
        }
        String todoNo = valueOf(amLine.get("wb20TodoNo"));
        if (todoNo.isEmpty()) {
            todoNo = valueOf(docInfo.get("erpBizKey"));
        }
        if (todoNo.isEmpty()) {
            return null;
        }
        Map<String, String> query = new HashMap<>();
        query.put("todoNo", todoNo);
        query.put("todoDiv2CodeId", div2);
        List<Map<String, String>> wbLines = wb20Svc.selectGetApprovalList(query);
        if (wbLines == null) {
            return null;
        }
        String approverId = valueOf(amLine.get("approverId"));
        for (Map<String, String> row : wbLines) {
            if (approverId.equalsIgnoreCase(valueOf(row.get("todoId")))
                    && !"Y".equals(row.get("sanctnSttus"))
                    && "평가".equals(valueOf(row.get("teamManager")))) {
                return row;
            }
        }
        return null;
    }

    private Map<String, Object> loadBizCoachingContext(Map<String, Object> docInfo, Map<String, Object> actingLine) {
        String erpBizType = valueOf(docInfo.get("erpBizType"));
        String erpBizKey = valueOf(docInfo.get("erpBizKey"));
        String div2 = valueOf(actingLine.get("wb20Div2CodeId"));
        if (erpBizKey.isEmpty()) {
            return null;
        }

        if ("QM01".equals(erpBizType)) {
            if (qm01Mapper == null) {
                return null;
            }
            String reqNo = erpBizKey.startsWith("RES") && erpBizKey.length() >= 10
                    ? "REQ" + erpBizKey.substring(3, 10) : erpBizKey;
            String rsltNo = erpBizKey.startsWith("RES")
                    ? erpBizKey
                    : (reqNo.startsWith("REQ") && reqNo.length() >= 10 ? "RES" + reqNo.substring(3, 10) : "");
            if (rsltNo.isEmpty()) {
                return null;
            }
            Map<String, String> reqParam = new HashMap<>();
            reqParam.put("reqNo", reqNo);
            reqParam.put("onlyLgistQM", "N");
            Map<String, String> reqInfo = qm01Mapper.selectQtyReqInfo(reqParam);
            if ("TODODIV2020".equals(div2) && (reqInfo == null || !"Y".equalsIgnoreCase(strVal(reqInfo, "sameTimeResult")))) {
                return null;
            }

            Map<String, String> respParam = new HashMap<>();
            respParam.put("rsltNo", rsltNo);
            Map<String, String> respInfo = qm01Mapper.selectQtyReqRespInfo(respParam);
            if (respInfo == null || respInfo.isEmpty()) {
                return null;
            }

            String partCd = strVal(reqInfo, "partCd");
            boolean normalOrder = "COBTP00".equals(partCd) || "COBTP01".equals(partCd)
                    || "COBTP04".equals(partCd) || "COBTP06".equals(partCd)
                    || "COBTP08".equals(partCd) || "COBTP09".equals(partCd);

            Map<String, Object> data = new HashMap<>();
            data.put("bizType", "QM01");
            data.put("reqNo", reqNo);
            data.put("rsltNo", rsltNo);
            data.put("partCd", partCd);
            data.put("subCd", strVal(respInfo, "subCd"));
            data.put("measRst", strVal(respInfo, "measRst"));
            data.put("actCnts", strVal(respInfo, "resltRst"));
            data.put("fdmtSolutCd", strVal(respInfo, "fdmtSolutCd"));
            data.put("fdmtSolutCnt", strVal(respInfo, "fdmtSolutCnt"));

            Map<String, Object> ctx = new HashMap<>();
            ctx.put("bizType", "QM01");
            ctx.put("todoDiv2CodeId", div2);
            ctx.put("reqNo", reqNo);
            ctx.put("rsltNo", rsltNo);
            ctx.put("rootCauseRequired", normalOrder ? "N" : "Y");
            ctx.put("data", data);
            return ctx;
        }

        if ("WB24".equals(erpBizType)) {
            if (wb24Mapper == null) {
                return null;
            }
            Map<String, String> issParam = new HashMap<>();
            issParam.put("issNo", erpBizKey);
            Map<String, String> issInfo = wb24Mapper.selectWbsIssueAmInfo(issParam);
            if (issInfo == null || issInfo.isEmpty()) {
                return null;
            }
            String issSts = strVal(issInfo, "issSts");
            Map<String, Object> data = new HashMap<>();
            data.put("bizType", "WB24");
            data.put("issNo", erpBizKey);
            data.put("issSts", issSts);
            data.put("subCd", strVal(issInfo, "subCd"));
            data.put("measRst", strVal(issInfo, "measRst"));
            data.put("actCnts", strVal(issInfo, "actCnts"));
            data.put("fdmtSolutCd", strVal(issInfo, "fdmtSolutCd"));
            data.put("fdmtSolutCnt", strVal(issInfo, "fdmtSolutCnt"));

            Map<String, Object> ctx = new HashMap<>();
            ctx.put("bizType", "WB24");
            ctx.put("todoDiv2CodeId", div2);
            ctx.put("issNo", erpBizKey);
            ctx.put("rootCauseRequired", "ISSSTS04".equals(issSts) ? "N" : "Y");
            ctx.put("data", data);
            return ctx;
        }
        return null;
    }

    private void validateAndCollectBizCoachingExtra(Map<String, Object> docLock, Map<String, Object> actingLine,
            Map<String, Object> paramMap, Map<String, String> extra) {
        if (findTeamManagerEvalWb20Row(docLock, actingLine) == null) {
            return;
        }
        Map<String, Object> ctx = loadBizCoachingContext(docLock, actingLine);
        if (ctx == null) {
            return;
        }
        boolean rootRequired = "Y".equals(ctx.get("rootCauseRequired"));
        boolean submittedFromAm = "Y".equalsIgnoreCase(valueOf(paramMap.get("bizCoachingSubmitted")));
        if (submittedFromAm) {
            String fdmtSolutCd = valueOf(paramMap.get("fdmtSolutCd"));
            String fdmtSolutCnt = valueOfRaw(paramMap.get("fdmtSolutCnt")).trim();
            if (rootRequired) {
                if (fdmtSolutCd.isEmpty()) {
                    throw new IllegalArgumentException("근본원인을 선택해주세요.");
                }
                if (fdmtSolutCnt.isEmpty()) {
                    throw new IllegalArgumentException("근본예방대책을 입력해주세요.");
                }
            }
            extra.put("bizCoachingSubmitted", "Y");
            extra.put("bizCoachingType", valueOf(ctx.get("bizType")));
            extra.put("bizTodoDiv2CodeId", valueOf(ctx.get("todoDiv2CodeId")));
            extra.put("bizReqNo", valueOf(ctx.get("reqNo")));
            extra.put("bizRsltNo", valueOf(ctx.get("rsltNo")));
            extra.put("bizIssNo", valueOf(ctx.get("issNo")));
            extra.put("bizMeasRst", valueOfRaw(paramMap.get("measRst")));
            extra.put("bizActCnts", valueOfRaw(paramMap.get("actCnts")));
            extra.put("bizFdmtSolutCd", fdmtSolutCd);
            extra.put("bizFdmtSolutCnt", fdmtSolutCnt);
        } else {
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) ctx.get("data");
            if (rootRequired) {
                String dbCd = data == null ? "" : valueOf(data.get("fdmtSolutCd"));
                String dbCnt = data == null ? "" : valueOf(data.get("fdmtSolutCnt"));
                if (dbCd.isEmpty() || dbCnt.isEmpty()) {
                    throw new IllegalArgumentException("평가팀장은 근본원인과 근본예방대책을 입력한 후 결재할 수 있습니다.");
                }
            }
            extra.put("bizCoachingRerenderOnly", "Y");
            extra.put("bizCoachingType", valueOf(ctx.get("bizType")));
            extra.put("bizTodoDiv2CodeId", valueOf(ctx.get("todoDiv2CodeId")));
            extra.put("bizReqNo", valueOf(ctx.get("reqNo")));
            extra.put("bizRsltNo", valueOf(ctx.get("rsltNo")));
            extra.put("bizIssNo", valueOf(ctx.get("issNo")));
        }
    }

    private void persistBizCoachingOnApproval(Map<String, Object> docLock, String userId, Map<String, String> extra) {
        if (extra == null) {
            return;
        }
        String docId = valueOf(docLock.get("docId"));
        if ("Y".equals(extra.get("bizCoachingSubmitted"))) {
            Map<String, Object> ctx = new HashMap<>();
            ctx.put("bizType", extra.get("bizCoachingType"));
            ctx.put("todoDiv2CodeId", extra.get("bizTodoDiv2CodeId"));
            ctx.put("reqNo", extra.get("bizReqNo"));
            ctx.put("rsltNo", extra.get("bizRsltNo"));
            ctx.put("issNo", extra.get("bizIssNo"));
            updateBizCoachingSourceTable(ctx,
                    extra.get("bizMeasRst"),
                    extra.get("bizActCnts"),
                    extra.get("bizFdmtSolutCd"),
                    extra.get("bizFdmtSolutCnt"),
                    userId,
                    "AM1201M01");
            rerenderBizDocHtml(docId, ctx, userId, "AM1201M01");
        } else if ("Y".equals(extra.get("bizCoachingRerenderOnly"))) {
            Map<String, Object> ctx = new HashMap<>();
            ctx.put("bizType", extra.get("bizCoachingType"));
            ctx.put("todoDiv2CodeId", extra.get("bizTodoDiv2CodeId"));
            ctx.put("reqNo", extra.get("bizReqNo"));
            ctx.put("rsltNo", extra.get("bizRsltNo"));
            ctx.put("issNo", extra.get("bizIssNo"));
            rerenderBizDocHtml(docId, ctx, userId, "AM1201M01");
        }
    }

    private void updateBizCoachingSourceTable(Map<String, Object> ctx, String measRst, String actCnts,
            String fdmtSolutCd, String fdmtSolutCnt, String userId, String pgmId) {
        String bizType = valueOf(ctx.get("bizType"));
        if ("QM01".equals(bizType) && qm01Mapper != null) {
            Map<String, String> upd = new HashMap<>();
            upd.put("rsltNo", valueOf(ctx.get("rsltNo")));
            upd.put("reqNo", valueOf(ctx.get("reqNo")));
            upd.put("measRst", measRst == null ? "" : measRst);
            upd.put("resltRst", actCnts == null ? "" : actCnts);
            upd.put("fdmtSolutCd", fdmtSolutCd == null ? "" : fdmtSolutCd);
            upd.put("fdmtSolutCnt", fdmtSolutCnt == null ? "" : fdmtSolutCnt);
            upd.put("userId", userId);
            upd.put("pgmId", pgmId);
            int updated = qm01Mapper.updateQualityResultComment(upd);
            if (updated < 1) {
                throw new IllegalStateException("품질요청 결과 자료를 업데이트하지 못했습니다.");
            }
        } else if ("WB24".equals(bizType) && wb24Mapper != null) {
            Map<String, String> upd = new HashMap<>();
            upd.put("issNo", valueOf(ctx.get("issNo")));
            upd.put("measRst", measRst == null ? "" : measRst);
            upd.put("actCnts", actCnts == null ? "" : actCnts);
            upd.put("fdmtSolutCd", fdmtSolutCd == null ? "" : fdmtSolutCd);
            upd.put("fdmtSolutCnt", fdmtSolutCnt == null ? "" : fdmtSolutCnt);
            upd.put("userId", userId);
            upd.put("pgmId", pgmId);
            int updated = wb24Mapper.updateIssueComment(upd);
            if (updated < 1) {
                throw new IllegalStateException("WBS 조치 자료를 업데이트하지 못했습니다.");
            }
        }
    }

    private String rerenderBizDocHtml(String docId, Map<String, Object> ctx, String userId, String pgmId) {
        if (docId == null || docId.isEmpty() || ctx == null) {
            return null;
        }
        String bizType = valueOf(ctx.get("bizType"));
        String div2 = valueOf(ctx.get("todoDiv2CodeId"));
        String renderedHtml = null;
        if ("QM01".equals(bizType) && qualityAmSyncAdapter != null) {
            Map<String, String> syncParam = new HashMap<>();
            syncParam.put("reqNo", valueOf(ctx.get("reqNo")));
            syncParam.put("rsltNo", valueOf(ctx.get("rsltNo")));
            syncParam.put("userId", userId);
            renderedHtml = qualityAmSyncAdapter.buildHtml(syncParam, div2);
        } else if ("WB24".equals(bizType) && wbsIssueAmSyncAdapter != null) {
            Map<String, String> syncParam = new HashMap<>();
            syncParam.put("issNo", valueOf(ctx.get("issNo")));
            syncParam.put("userId", userId);
            renderedHtml = wbsIssueAmSyncAdapter.buildHtml(syncParam, div2);
        }
        if (renderedHtml != null && !renderedHtml.isEmpty()) {
            Map<String, Object> htmlParam = new HashMap<>();
            htmlParam.put("docId", docId);
            htmlParam.put("docRenderHtml", renderedHtml);
            htmlParam.put("userId", userId);
            htmlParam.put("pgmId", pgmId);
            am11Mapper.updateDocRenderHtmlById(htmlParam);
        }
        return renderedHtml;
    }

    private static String valueOfRaw(Object obj) {
        return obj == null ? "" : String.valueOf(obj);
    }

    private static String strVal(Map<?, ?> map, String key) {
        if (map == null || key == null) {
            return "";
        }
        Object v = map.get(key);
        return v == null ? "" : String.valueOf(v);
    }

    private void enqueueApprovalNotification(Map<String, Object> notifParam, Map<String, Object> source) {
        if (source == null || approvalQueueSvc == null) {
            return;
        }
        String erpBizType = valueOf(source.get("erpBizType"));
        String eventType = valueOf(notifParam.get("eventType"));
        if (("PM51".equals(erpBizType) || "PM52".equals(erpBizType)) && "COMPLETE".equals(eventType)) {
            // 커밋 후 COMPLETE 리스너가 등록 템플릿으로 한 번만 적재한다.
            return;
        }
        if (("PM51".equals(erpBizType) || "PM52".equals(erpBizType))
                && ("SUBMIT".equals(eventType) || "APPROVE_NEXT".equals(eventType))) {
            // 출장 결재요청은 AM에서 개방한 수신자별로 상세 템플릿을 생성하여 큐에 적재한다.
            // 일반 문구 큐와 기존 첫 결재자 이벤트가 같은 요청을 다시 발송하지 않게 분리한다.
            if (valueOf(notifParam.get("receiverId")).isEmpty()) return;
            Map<String, Object> query = new HashMap<>(source);
            query.put("docId", notifParam.get("docId"));
            query.put("userId", notifParam.get("receiverId"));
            Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(query);
            if (docInfo == null) {
                throw new IllegalStateException("출장 결재 알림의 원본 결재문서를 찾을 수 없습니다.");
            }
            Map<String, Object> extraInfo = new HashMap<>(source);
            extraInfo.putAll(docInfo);
            List<Map<String, Object>> notificationLines = am11Mapper.selectApprovalLineList(query);
            for (Map<String, Object> line : notificationLines) {
                if ("PENDING".equals(line.get("lineStatus"))
                        && valueOf(notifParam.get("receiverId")).equals(valueOf(line.get("approverId")))) {
                    // 최초 요청은 신청인, 이후 요청은 직전 결재자(대결이면 실제 처리자)가 발신자다.
                    String senderId = valueOf(docInfo.get("draUserId"));
                    String senderNm = valueOf(docInfo.get("draUserNm"));
                    int previousSeq = 0;
                    if (!"SUBMIT".equals(eventType)) {
                        int receiverSeq = Integer.parseInt(valueOf(line.get("lineSeq")));
                        for (Map<String, Object> previous : notificationLines) {
                            int seq = Integer.parseInt(valueOf(previous.get("lineSeq")));
                            if (seq < receiverSeq && seq > previousSeq && "APPROVED".equals(previous.get("lineStatus"))
                                    && ("APPR".equals(lineTypeOf(previous)) || "AGREE".equals(lineTypeOf(previous)))) {
                                previousSeq = seq;
                                senderId = valueOf(previous.get("actualUserId"));
                                senderNm = valueOf(previous.get("actualUserNm"));
                                if (senderId.isEmpty()) {
                                    senderId = valueOf(previous.get("approverId"));
                                    senderNm = valueOf(previous.get("approverNm"));
                                }
                            }
                        }
                    }
                    extraInfo.put("notificationSenderId", senderId);
                    extraInfo.put("notificationSenderNm", senderNm);
                    extraInfo.put("initialTripNotification", "SUBMIT".equals(eventType));
                    extraInfo.put("wb20TodoNo", line.get("wb20TodoNo"));
                    extraInfo.put("todoDiv2CodeId", line.get("wb20Div2CodeId"));
                    extraInfo.put("rcvTodoDiv2CodeId", line.get("wb20Div2CodeId"));
                    extraInfo.put("rcvSanctnSn", line.get("wb20SanctnSn"));
                    eventPublisher.publishEvent(new ApprovalEvent(
                            "TRIP_APPROVAL_REQUEST", valueOf(notifParam.get("docId")),
                            valueOf(docInfo.get("docNo")), valueOf(docInfo.get("docTitle")),
                            valueOf(docInfo.get("draUserId")), valueOf(docInfo.get("draUserNm")),
                            valueOf(notifParam.get("receiverId")), valueOf(line.get("approverNm")), extraInfo));
                    return;
                }
            }
            throw new IllegalStateException("출장 결재 알림의 현재 대기 결재선을 찾을 수 없습니다.");
        }
        // COMPLETE / ARBIT / CANCEL 은 직후 발행되는 ApprovalEvent 리스너가 승인된 10009(TMPLATDIV06) 템플릿으로 발송하므로
        // 평문(10003) 중복 큐 적재를 차단해 템플릿 불일치 오류를 방지한다.
        if ("COMPLETE".equals(eventType) || "ARBIT".equals(eventType) || "CANCEL".equals(eventType)) {
            return;
        }
        String todoNo = valueOf(source.get("todoNo"));
        if (todoNo.isEmpty()) todoNo = valueOf(source.get("wb20TodoNo"));
        if (todoNo.isEmpty()) todoNo = valueOf(source.get("erpBizKey"));
        String todoDiv2CodeId = valueOf(source.get("todoDiv2CodeId"));
        if (todoDiv2CodeId.isEmpty()) todoDiv2CodeId = valueOf(source.get("wb20Div2CodeId"));
        if (todoNo.isEmpty() || todoDiv2CodeId.isEmpty()) {
            logger.warn("결재 원천 식별값 누락으로 카카오 알림 발송 생략: docId={}", notifParam.get("docId"));
            return;
        }
        // 병렬 결재자(APPR/AGREE) 및 협조(COOP) 알림도 평문(10003) 큐 대신 승인된 10009(TMPLATDIV06) 이벤트로 통일 발송한다.
        String receiverId = valueOf(notifParam.get("receiverId"));
        if (receiverId.isEmpty()) {
            return;
        }
        String docId = valueOf(notifParam.get("docId"));
        Map<String, Object> extraInfo = new HashMap<>(source);
        extraInfo.put("todoNo", todoNo);
        extraInfo.put("todoDiv2CodeId", todoDiv2CodeId);
        if (valueOf(extraInfo.get("docNo")).isEmpty()
                || valueOf(extraInfo.get("docTitle")).isEmpty()
                || valueOf(extraInfo.get("draUserNm")).isEmpty()
                || valueOf(extraInfo.get("coCd")).isEmpty()) {
            Map<String, Object> docQuery = new HashMap<>();
            docQuery.put("docId", docId);
            docQuery.put("userId", receiverId);
            Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(docQuery);
            if (docInfo != null) {
                for (Map.Entry<String, Object> entry : docInfo.entrySet()) {
                    if (valueOf(extraInfo.get(entry.getKey())).isEmpty() && entry.getValue() != null) {
                        extraInfo.put(entry.getKey(), entry.getValue());
                    }
                }
            }
        }
        boolean isCoopNotif = valueOf(notifParam.get("notifTitle")).contains("협조");
        eventPublisher.publishEvent(new ApprovalEvent(
                isCoopNotif ? "COOP_REQUEST" : "PARALLEL_REQUEST",
                docId,
                valueOf(extraInfo.get("docNo")),
                valueOf(extraInfo.get("docTitle")),
                valueOf(extraInfo.get("draUserId")),
                valueOf(extraInfo.get("draUserNm")),
                receiverId,
                valueOf(notifParam.get("receiverNm")),
                extraInfo));
    }

    private void copyApprovalTodoIdentity(Map<String, Object> target, Map<String, Object> source) {
        if (target == null || source == null) return;
        if (!valueOf(target.get("todoNo")).isEmpty()) return;
        String todoNo = valueOf(source.get("todoNo"));
        if (todoNo.isEmpty()) todoNo = valueOf(source.get("wb20TodoNo"));
        if (todoNo.isEmpty()) todoNo = valueOf(source.get("erpBizKey"));
        String div2 = valueOf(source.get("todoDiv2CodeId"));
        if (div2.isEmpty()) div2 = valueOf(source.get("wb20Div2CodeId"));
        if (!todoNo.isEmpty()) target.put("todoNo", todoNo);
        if (!div2.isEmpty()) target.put("todoDiv2CodeId", div2);
    }
}
