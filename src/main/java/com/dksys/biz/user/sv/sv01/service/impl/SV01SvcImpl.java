package com.dksys.biz.user.sv.sv01.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dksys.biz.user.am.notification.ApprovalNotificationHistorySvc;
import com.dksys.biz.user.am.notification.Kakao10009MessageBuilder;
import com.dksys.biz.user.am.notification.Kakao10009Sender;
import com.dksys.biz.user.sv.sv01.mapper.SV01Mapper;
import com.dksys.biz.user.sv.sv01.service.SV01Svc;

@Service
@Transactional(rollbackFor = Exception.class)
public class SV01SvcImpl implements SV01Svc {

    private static final String STATUS_OPEN = "OPEN";
    private static final String STATUS_CLOSED = "CLOSED";
    private static final String FREQ_NEVER = "NEVER";
    private static final int SMALL_GROUP_THRESHOLD = 5;

    private static final Set<String> VALID_FREQ_SET = new HashSet<>(
            Arrays.asList("DAILY", "W2_4", "W1", "M1_3", "RARE", "NEVER"));

    private static final Set<String> LOW_FREQ_SET = new HashSet<>(
            Arrays.asList("M1_3", "RARE", "NEVER"));

    private static final Set<String> ACTIVE_FREQ_SET = new HashSet<>(
            Arrays.asList("DAILY", "W2_4", "W1"));

    private static final Set<String> VALID_SCALE_SET = new HashSet<>(
            Arrays.asList("1", "2", "3", "4", "5", "NA"));

    private static final Set<String> VALID_WEEKLY_CHG_SET = new HashSet<>(
            Arrays.asList("SAVE5H", "SAVE2_5H", "SAVE1_2H", "SAVE_LT1H", "SAME", "UP", "NA"));

    private static final Set<String> VALID_FOLLOWUP_SET = new HashSet<>(
            Arrays.asList("DIRECT", "MSG", "NONE"));

    private static final Set<String> EXCLUDED_DEPT_SET = new HashSet<>(
            Arrays.asList(
                    "조리실", "내무", "국내영업", "해외영업",
                    "선행개발", "개발설계", "양산설계", "양산설계2",
                    "생산", "실적관리용", "실적관리용 부서"));

    private static final Logger logger = LoggerFactory.getLogger(SV01SvcImpl.class);

    @Value("${kakaoSend:false}")
    private boolean kakaoSend;

    @Autowired
    private SV01Mapper sv01Mapper;

    @Autowired(required = false)
    private Kakao10009Sender kakao10009Sender;

    @Autowired(required = false)
    private Kakao10009MessageBuilder kakao10009MessageBuilder;

    @Autowired(required = false)
    private ApprovalNotificationHistorySvc notificationHistorySvc;

    @Override
    public List<Map<String, Object>> selectSurveyList(Map<String, Object> paramMap) {
        return sv01Mapper.selectSurveyList(paramMap);
    }

    @Override
    public Map<String, Object> selectSurveyFormData(Map<String, Object> paramMap) {
        Map<String, Object> result = new LinkedHashMap<>();

        List<Map<String, Object>> surveyList = sv01Mapper.selectSurveyList(
                Collections.<String, Object>singletonMap("useYn", "Y"));
        result.put("surveyList", surveyList);

        String surveyId = str(paramMap.get("surveyId"));
        if (surveyId.isEmpty() && surveyList != null && !surveyList.isEmpty()) {
            surveyId = str(surveyList.get(0).get("surveyId"));
        }

        if (surveyId.isEmpty()) {
            result.put("surveyInfo", null);
            result.put("participatedYn", "N");
            result.put("deptOptions", Collections.emptyList());
            result.put("jobOptions", Collections.emptyList());
            result.put("funcOptions", Collections.emptyList());
            return result;
        }

        Map<String, Object> queryParam = new HashMap<>();
        queryParam.put("surveyId", surveyId);
        Map<String, Object> surveyInfo = sv01Mapper.selectSurveyInfo(queryParam);
        result.put("surveyInfo", surveyInfo);

        String userId = str(paramMap.get("userId"));
        String participatedYn = "N";
        int targetCnt = 0;
        String targetModeYn = "N";
        String targetAllowedYn = "Y";

        if (surveyInfo != null) {
            targetCnt = sv01Mapper.selectSurveyTargetTotalCount(queryParam);
            targetModeYn = targetCnt > 0 ? "Y" : "N";
            if (!userId.isEmpty()) {
                queryParam.put("userId", userId);
                Map<String, Object> userProfile = sv01Mapper.selectSurveyUserProfile(queryParam);
                result.put("userProfile", userProfile);
                int partCnt = sv01Mapper.selectParticipateCount(queryParam);
                participatedYn = partCnt > 0 ? "Y" : "N";
                if (targetCnt > 0) {
                    int isTarget = sv01Mapper.selectIsSurveyTarget(queryParam);
                    targetAllowedYn = isTarget > 0 ? "Y" : "N";
                    // 진행 중 설문의 지정 대상자가 미참여 상태로 설문 문항을 열람할 때 열람 이력 기록
                    if (isTarget > 0
                            && "Y".equals(str(surveyInfo.get("useYn")))
                            && STATUS_OPEN.equals(str(surveyInfo.get("statusCd")))
                            && "N".equals(participatedYn)) {
                        String viewChannel = "MOBILE".equalsIgnoreCase(str(paramMap.get("channelCd"))) ? "MOBILE" : "PC";
                        Map<String, Object> viewParam = new HashMap<>();
                        viewParam.put("surveyId", surveyId);
                        viewParam.put("userId", userId);
                        viewParam.put("channelCd", viewChannel);
                        sv01Mapper.updateTargetViewInfo(viewParam);
                    }
                }
            }
        }
        result.put("participatedYn", participatedYn);
        result.put("targetCnt", targetCnt);
        result.put("targetModeYn", targetModeYn);
        result.put("targetAllowedYn", targetAllowedYn);
        result.put("periodState", resolvePeriodState(surveyInfo));

        if (surveyInfo != null) {
            List<String> deptOptions = resolveDeptOptions(surveyInfo, str(paramMap.get("coCd")));
            List<String> jobOptions = splitLines(str(surveyInfo.get("jobOptText")));
            List<String> funcOptions = splitLines(str(surveyInfo.get("funcOptText")));
            result.put("deptOptions", deptOptions);
            result.put("jobOptions", jobOptions);
            result.put("funcOptions", funcOptions);
            result.put("totalParticipateCnt", sv01Mapper.selectTotalParticipateCount(queryParam));
        } else {
            result.put("deptOptions", Collections.emptyList());
            result.put("jobOptions", Collections.emptyList());
            result.put("funcOptions", Collections.emptyList());
            result.put("totalParticipateCnt", 0);
        }

        return result;
    }

    @Override
    public int submitSurveyResponse(Map<String, Object> paramMap) {
        String surveyId = str(paramMap.get("surveyId"));
        String userId = str(paramMap.get("userId"));
        String channelCd = str(paramMap.get("channelCd"));
        if (channelCd.isEmpty()) {
            channelCd = "PC";
        }

        if (surveyId.isEmpty()) {
            throw new IllegalArgumentException("설문 ID가 누락되었습니다.");
        }
        if (userId.isEmpty()) {
            throw new IllegalArgumentException("로그인 사용자 정보를 확인할 수 없습니다. 다시 로그인해 주세요.");
        }

        // [Final Pre-Check 1] 실시간 설문 상태 재조회
        Map<String, Object> checkParam = new HashMap<>();
        checkParam.put("surveyId", surveyId);
        Map<String, Object> surveyInfo = sv01Mapper.selectSurveyInfo(checkParam);
        if (surveyInfo == null || !"Y".equals(str(surveyInfo.get("useYn")))) {
            throw new IllegalStateException("존재하지 않거나 사용 중지된 설문입니다.");
        }
        if (!STATUS_OPEN.equals(str(surveyInfo.get("statusCd")))) {
            throw new IllegalStateException("이미 마감된 설문입니다. 더 이상 응답을 제출할 수 없습니다.");
        }
        String periodState = resolvePeriodState(surveyInfo);
        if ("BEFORE".equals(periodState)) {
            throw new IllegalStateException("설문 참여 시작일(" + str(surveyInfo.get("startDt")) + ") 이전에는 제출할 수 없습니다.");
        }
        if ("EXPIRED".equals(periodState)) {
            throw new IllegalStateException("설문 기간(" + str(surveyInfo.get("endDt")) + " 마감)이 종료되어 제출할 수 없습니다.");
        }

        // [Final Pre-Check 1-2] 사전 지정 대상자 여부 재조회 (대상자가 1명 이상 지정된 설문인 경우)
        int targetTotalCnt = sv01Mapper.selectSurveyTargetTotalCount(checkParam);
        checkParam.put("userId", userId);
        if (targetTotalCnt > 0) {
            int isTargetCnt = sv01Mapper.selectIsSurveyTarget(checkParam);
            if (isTargetCnt == 0) {
                throw new IllegalStateException("본 설문의 대상자로 지정되어 있지 않아 참여할 수 없습니다.");
            }
        }

        // [Final Pre-Check 2] 실시간 중복 참여 여부 재조회 (TB_SV01P01)
        int alreadyParticipated = sv01Mapper.selectParticipateCount(checkParam);
        if (alreadyParticipated > 0) {
            throw new IllegalStateException("이미 해당 설문에 참여하셨습니다. 중복 제출할 수 없습니다.");
        }

        // [Final Pre-Check 3] 서버 측 필수 문항 및 분기 로직 검증
        String anonYn = "Y".equals(str(surveyInfo.get("anonYn"))) ? "Y" : "N";
        String aiSecYn = "Y".equals(str(surveyInfo.get("aiSecYn"))) ? "Y" : "N";
        paramMap.put("resolvedAnonYn", anonYn);
        boolean isAnon = "Y".equals(anonYn);
        boolean includeAiSec = "Y".equals(aiSecYn);

        String respUserId = "";
        String respUserNm = "";
        String respDeptId = "";
        String respDeptNm = "";
        String respLevelNm = "";
        if (!isAnon) {
            Map<String, Object> prof = sv01Mapper.selectSurveyUserProfile(checkParam);
            respUserId = userId;
            if (prof != null) {
                respUserNm = str(prof.get("userNm"));
                respDeptId = str(prof.get("deptId"));
                respDeptNm = str(prof.get("deptNm"));
                respLevelNm = str(prof.get("levelNm"));
            }
            if (respUserNm.isEmpty()) {
                respUserNm = userId;
            }
        }

        String q1Dept = defaultIfEmpty(str(paramMap.get("q1Dept")), !isAnon && !respDeptNm.isEmpty() ? respDeptNm : "NO_RESP");
        String q1DeptEtc = "ETC".equals(q1Dept) ? str(paramMap.get("q1DeptEtc")) : "";
        if ("ETC".equals(q1Dept) && q1DeptEtc.isEmpty()) {
            throw new IllegalArgumentException("Q1 소속 부서의 [기타] 내용을 입력해 주세요.");
        }

        String q2Job = defaultIfEmpty(str(paramMap.get("q2Job")), "NO_RESP");
        String q2JobEtc = "ETC".equals(q2Job) ? str(paramMap.get("q2JobEtc")) : "";
        if ("ETC".equals(q2Job) && q2JobEtc.isEmpty()) {
            throw new IllegalArgumentException("Q2 주요 직무의 [기타] 내용을 입력해 주세요.");
        }

        String q3Tenure = defaultIfEmpty(str(paramMap.get("q3Tenure")), "NO_RESP");

        String q4Freq = str(paramMap.get("q4Freq"));
        if (!VALID_FREQ_SET.contains(q4Freq)) {
            throw new IllegalArgumentException("Q4(최근 1개월 시스템 사용 빈도)를 선택해 주세요.");
        }

        boolean isNever = FREQ_NEVER.equals(q4Freq);
        boolean needQ8 = LOW_FREQ_SET.contains(q4Freq);

        String q5Period = isNever ? "" : str(paramMap.get("q5Period"));
        String q6Funcs = isNever ? "" : str(paramMap.get("q6Funcs"));
        String q6FuncsEtc = isNever ? "" : str(paramMap.get("q6FuncsEtc"));
        String q7Env = isNever ? "" : str(paramMap.get("q7Env"));
        String q7EnvEtc = isNever ? "" : str(paramMap.get("q7EnvEtc"));
        String q8Reasons = needQ8 ? str(paramMap.get("q8Reasons")) : "";
        String q8ReasonsEtc = needQ8 ? str(paramMap.get("q8ReasonsEtc")) : "";

        String q9TimeChg = isNever ? "" : str(paramMap.get("q9TimeChg"));
        String q9MainTask = isNever ? "" : str(paramMap.get("q9MainTask"));
        String q9WeeklyChg = isNever ? "" : str(paramMap.get("q9WeeklyChg"));
        String q101 = isNever ? "" : str(paramMap.get("q101"));
        String q102 = isNever ? "" : str(paramMap.get("q102"));
        String q103 = isNever ? "" : str(paramMap.get("q103"));
        String q104 = isNever ? "" : str(paramMap.get("q104"));
        String q105 = isNever ? "" : str(paramMap.get("q105"));
        String q106 = isNever ? "" : str(paramMap.get("q106"));
        String q11BeforeTxt = isNever ? "" : str(paramMap.get("q11BeforeTxt"));
        String q11ChangeTxt = isNever ? "" : str(paramMap.get("q11ChangeTxt"));

        String q121 = isNever ? "" : str(paramMap.get("q121"));
        String q122 = isNever ? "" : str(paramMap.get("q122"));
        String q123 = isNever ? "" : str(paramMap.get("q123"));
        String q124 = isNever ? "" : str(paramMap.get("q124"));
        String q12ImproveTxt = isNever ? "" : str(paramMap.get("q12ImproveTxt"));
        Integer q13Satisfaction = null;

        String q14Pains = isNever ? "" : str(paramMap.get("q14Pains"));
        String q14PainsEtc = isNever ? "" : str(paramMap.get("q14PainsEtc"));
        String q15Priority = isNever ? "" : str(paramMap.get("q15Priority"));
        String q15PriorityEtc = isNever ? "" : str(paramMap.get("q15PriorityEtc"));

        if (!isNever) {
            if (q5Period.isEmpty()) {
                throw new IllegalArgumentException("Q5(실제 업무 사용 기간)를 선택해 주세요.");
            }
            if (q6Funcs.isEmpty()) {
                throw new IllegalArgumentException("Q6(주로 활용하는 업무 또는 기능)을 1개 이상 선택해 주세요.");
            }
            if (splitPipe(q6Funcs).contains("ETC")) {
                if (q6FuncsEtc.isEmpty()) {
                    throw new IllegalArgumentException("Q6 [기타] 항목의 내용을 입력해 주세요.");
                }
            } else {
                q6FuncsEtc = "";
            }
            if (q7Env.isEmpty()) {
                throw new IllegalArgumentException("Q7(주 사용 환경)을 선택해 주세요.");
            }
            if ("ETC".equals(q7Env)) {
                if (q7EnvEtc.isEmpty()) {
                    throw new IllegalArgumentException("Q7 [기타] 환경 내용을 입력해 주세요.");
                }
            } else {
                q7EnvEtc = "";
            }
            if (q9TimeChg.isEmpty()) {
                throw new IllegalArgumentException("Q9(업무 처리 시간 변화)를 선택해 주세요.");
            }
            if (!VALID_WEEKLY_CHG_SET.contains(q9WeeklyChg)) {
                throw new IllegalArgumentException("Q9-1(대표 업무 주간 소요 시간 변화)을 선택해 주세요.");
            }
            validateScale("Q10-1", q101);
            validateScale("Q10-2", q102);
            validateScale("Q10-3", q103);
            validateScale("Q10-4", q104);
            validateScale("Q10-5", q105);
            validateScale("Q10-6", q106);
            validateScale("Q12-1", q121);
            validateScale("Q12-2", q122);
            validateScale("Q12-3", q123);
            validateScale("Q12-4", q124);

            boolean hasQ12Negative = isNegativeScale(q121) || isNegativeScale(q122)
                    || isNegativeScale(q123) || isNegativeScale(q124);
            if (hasQ12Negative) {
                if (q12ImproveTxt.isEmpty()) {
                    throw new IllegalArgumentException("Q12에서 1점(전혀 아님) 또는 2점(그렇지 않음)을 선택하셨습니다. 개선 요청 의견을 입력해 주세요.");
                }
            } else {
                q12ImproveTxt = "";
            }

            String q13Raw = str(paramMap.get("q13Satisfaction"));
            if (q13Raw.isEmpty()) {
                throw new IllegalArgumentException("Q13(전반적인 만족도)을 선택해 주세요.");
            }
            try {
                int sat = Integer.parseInt(q13Raw);
                if (sat < 1 || sat > 5) {
                    throw new IllegalArgumentException("Q13(전반적인 만족도)은 1~5점 사이여야 합니다.");
                }
                q13Satisfaction = sat;
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Q13(전반적인 만족도) 값이 올바르지 않습니다.");
            }

            if (q14Pains.isEmpty()) {
                throw new IllegalArgumentException("Q14(가장 큰 불편 사항)을 선택해 주세요.");
            }
            List<String> painItems = splitPipe(q14Pains);
            if (painItems.size() > 2) {
                throw new IllegalArgumentException("Q14(가장 큰 불편 사항)은 최대 2개까지만 선택할 수 있습니다.");
            }
            if (painItems.contains("ETC")) {
                if (q14PainsEtc.isEmpty()) {
                    throw new IllegalArgumentException("Q14 [기타] 불편 사항을 입력해 주세요.");
                }
            } else {
                q14PainsEtc = "";
            }
            if (q15Priority.isEmpty()) {
                throw new IllegalArgumentException("Q15(최우선 개선 항목)을 선택해 주세요.");
            }
            if ("ETC".equals(q15Priority)) {
                if (q15PriorityEtc.isEmpty()) {
                    throw new IllegalArgumentException("Q15 [기타] 우선 개선 항목을 입력해 주세요.");
                }
            } else {
                q15PriorityEtc = "";
            }
        }

        if (needQ8) {
            if (q8Reasons.isEmpty()) {
                throw new IllegalArgumentException("Q8(사용하지 않거나 적게 사용하는 이유)을 1개 이상 선택해 주세요.");
            }
            if (splitPipe(q8Reasons).contains("ETC")) {
                if (q8ReasonsEtc.isEmpty()) {
                    throw new IllegalArgumentException("Q8 [기타] 사유를 입력해 주세요.");
                }
            } else {
                q8ReasonsEtc = "";
            }
        }

        String q16AddFuncTxt = str(paramMap.get("q16AddFuncTxt"));
        String q16TargetMenu = str(paramMap.get("q16TargetMenu"));
        String q16FollowupYn = isAnon ? "" : str(paramMap.get("q16FollowupYn"));
        String q17FreeTxt = str(paramMap.get("q17FreeTxt"));

        if (!isAnon && !VALID_FOLLOWUP_SET.contains(q16FollowupYn)) {
            throw new IllegalArgumentException("Q16-1(전산실 후속 협의 의향)을 선택해 주세요.");
        }

        // 생성형 AI · RAG 챗봇 문항 검증 (AI_SEC_YN = 'Y' 인 설문에만 적용)
        String qAiRagFuncs = includeAiSec ? str(paramMap.get("qAiRagFuncs")) : "";
        String qAiRagFuncsEtc = includeAiSec ? str(paramMap.get("qAiRagFuncsEtc")) : "";
        String qAiEmbedDocs = includeAiSec ? str(paramMap.get("qAiEmbedDocs")) : "";
        String qAiEmbedDocsEtc = includeAiSec ? str(paramMap.get("qAiEmbedDocsEtc")) : "";
        String qAiNewSvcTxt = includeAiSec ? str(paramMap.get("qAiNewSvcTxt")) : "";
        String qAiConcernTxt = includeAiSec ? str(paramMap.get("qAiConcernTxt")) : "";

        if (includeAiSec) {
            if (qAiRagFuncs.isEmpty()) {
                throw new IllegalArgumentException("Q17(생성형 AI RAG 챗봇에서 바라는 기능)을 선택해 주세요. (최대 3개)");
            }
            List<String> aiRagItems = splitPipe(qAiRagFuncs);
            if (aiRagItems.size() > 3) {
                throw new IllegalArgumentException("Q17(생성형 AI RAG 챗봇에서 바라는 기능)은 최대 3개까지만 선택할 수 있습니다.");
            }
            if (aiRagItems.contains("ETC")) {
                if (qAiRagFuncsEtc.isEmpty()) {
                    throw new IllegalArgumentException("Q17 [기타] 희망 기능을 입력해 주세요.");
                }
            } else {
                qAiRagFuncsEtc = "";
            }

            if (qAiEmbedDocs.isEmpty()) {
                throw new IllegalArgumentException("Q18(RAG 챗봇에 우선 임베딩되었으면 하는 사내 자료)을 선택해 주세요.");
            }
            if (splitPipe(qAiEmbedDocs).contains("ETC")) {
                if (qAiEmbedDocsEtc.isEmpty()) {
                    throw new IllegalArgumentException("Q18 [기타] 희망 사내 자료를 입력해 주세요.");
                }
            } else {
                qAiEmbedDocsEtc = "";
            }
        }

        // [Final Pre-Check 4] Tibero VARCHAR2(BYTE) 한도 사전 검증 (한글 3바이트 초과 DB 에러 예방)
        validateUtf8MaxBytes("Q1 [기타] 소속 부서", q1DeptEtc, 200);
        validateUtf8MaxBytes("Q2 [기타] 주요 직무", q2JobEtc, 200);
        validateUtf8MaxBytes("Q6 활용 업무/기능", q6Funcs, 2000);
        validateUtf8MaxBytes("Q6 [기타] 활용 기능", q6FuncsEtc, 300);
        validateUtf8MaxBytes("Q7 [기타] 사용 환경", q7EnvEtc, 200);
        validateUtf8MaxBytes("Q8 미사용 사유", q8Reasons, 1000);
        validateUtf8MaxBytes("Q8 [기타] 사유", q8ReasonsEtc, 300);
        validateUtf8MaxBytes("Q9-1 대표 변화 업무명", q9MainTask, 300);
        validateUtf8MaxBytes("Q11 시스템 사용 전 업무 방식", q11BeforeTxt, 2000);
        validateUtf8MaxBytes("Q11 시스템 사용 후 달라진 점", q11ChangeTxt, 2000);
        validateUtf8MaxBytes("Q12 개선 요청 의견", q12ImproveTxt, 2000);
        validateUtf8MaxBytes("Q14 불편 사항", q14Pains, 500);
        validateUtf8MaxBytes("Q14 [기타] 불편 사항", q14PainsEtc, 300);
        validateUtf8MaxBytes("Q15 [기타] 우선 개선", q15PriorityEtc, 300);
        validateUtf8MaxBytes("Q16 추가 희망 기능", q16AddFuncTxt, 2000);
        validateUtf8MaxBytes("Q16-1 개선 시급 메뉴/화면명", q16TargetMenu, 300);
        if (includeAiSec) {
            validateUtf8MaxBytes("Q17 RAG 희망 기능", qAiRagFuncs, 1000);
            validateUtf8MaxBytes("Q17 [기타] RAG 희망 기능", qAiRagFuncsEtc, 300);
            validateUtf8MaxBytes("Q18 임베딩 희망 자료", qAiEmbedDocs, 1000);
            validateUtf8MaxBytes("Q18 [기타] 임베딩 자료", qAiEmbedDocsEtc, 300);
            validateUtf8MaxBytes("Q19 추가 AI 서비스 의견", qAiNewSvcTxt, 2000);
            validateUtf8MaxBytes("Q20 AI 우려·요청 의견", qAiConcernTxt, 2000);
        }
        validateUtf8MaxBytes("자유 의견", q17FreeTxt, 2000);

        // 1) 참여 이력 등록 (중복 방지 전용 - 동시 제출 시 PK 제약으로 롤백)
        Map<String, Object> partParam = new HashMap<>();
        partParam.put("surveyId", surveyId);
        partParam.put("userId", userId);
        partParam.put("channelCd", channelCd);
        try {
            sv01Mapper.insertParticipateHistory(partParam);
        } catch (DuplicateKeyException e) {
            throw new IllegalStateException("이미 해당 설문에 참여하셨습니다. 중복 제출할 수 없습니다.");
        }

        // 2) 응답 본문 등록 (기명 시 응답자 정보·제출일시 저장, 익명 시 NULL)
        Map<String, Object> respParam = new HashMap<>();
        respParam.put("respId", UUID.randomUUID().toString().replace("-", "").toUpperCase());
        respParam.put("surveyId", surveyId);
        respParam.put("channelCd", channelCd);
        respParam.put("anonYn", anonYn);
        respParam.put("respUserId", isAnon ? null : respUserId);
        respParam.put("respUserNm", isAnon ? null : respUserNm);
        respParam.put("respDeptId", isAnon ? null : respDeptId);
        respParam.put("respDeptNm", isAnon ? null : respDeptNm);
        respParam.put("respLevelNm", isAnon ? null : respLevelNm);
        respParam.put("q1Dept", q1Dept);
        respParam.put("q1DeptEtc", q1DeptEtc);
        respParam.put("q2Job", q2Job);
        respParam.put("q2JobEtc", q2JobEtc);
        respParam.put("q3Tenure", q3Tenure);
        respParam.put("q4Freq", q4Freq);
        respParam.put("q5Period", q5Period);
        respParam.put("q6Funcs", q6Funcs);
        respParam.put("q6FuncsEtc", q6FuncsEtc);
        respParam.put("q7Env", q7Env);
        respParam.put("q7EnvEtc", q7EnvEtc);
        respParam.put("q8Reasons", q8Reasons);
        respParam.put("q8ReasonsEtc", q8ReasonsEtc);
        respParam.put("q9TimeChg", q9TimeChg);
        respParam.put("q9MainTask", q9MainTask);
        respParam.put("q9WeeklyChg", q9WeeklyChg);
        respParam.put("q101", q101);
        respParam.put("q102", q102);
        respParam.put("q103", q103);
        respParam.put("q104", q104);
        respParam.put("q105", q105);
        respParam.put("q106", q106);
        respParam.put("q11BeforeTxt", q11BeforeTxt);
        respParam.put("q11ChangeTxt", q11ChangeTxt);
        respParam.put("q121", q121);
        respParam.put("q122", q122);
        respParam.put("q123", q123);
        respParam.put("q124", q124);
        respParam.put("q12ImproveTxt", q12ImproveTxt);
        respParam.put("q13Satisfaction", q13Satisfaction);
        respParam.put("q14Pains", q14Pains);
        respParam.put("q14PainsEtc", q14PainsEtc);
        respParam.put("q15Priority", q15Priority);
        respParam.put("q15PriorityEtc", q15PriorityEtc);
        respParam.put("q16AddFuncTxt", q16AddFuncTxt);
        respParam.put("q16TargetMenu", q16TargetMenu);
        respParam.put("q16FollowupYn", q16FollowupYn);
        respParam.put("qAiRagFuncs", qAiRagFuncs);
        respParam.put("qAiRagFuncsEtc", qAiRagFuncsEtc);
        respParam.put("qAiEmbedDocs", qAiEmbedDocs);
        respParam.put("qAiEmbedDocsEtc", qAiEmbedDocsEtc);
        respParam.put("qAiNewSvcTxt", qAiNewSvcTxt);
        respParam.put("qAiConcernTxt", qAiConcernTxt);
        respParam.put("q17FreeTxt", q17FreeTxt);

        return sv01Mapper.insertSurveyResponse(respParam);
    }

    @Override
    public Map<String, Object> saveSurveyConfig(Map<String, Object> paramMap) {
        String surveyTitle = str(paramMap.get("surveyTitle"));
        String systemNm = str(paramMap.get("systemNm"));
        if (surveyTitle.isEmpty()) {
            throw new IllegalArgumentException("설문 제목을 입력해 주세요.");
        }
        if (systemNm.isEmpty()) {
            throw new IllegalArgumentException("시스템명을 입력해 주세요.");
        }

        validateUtf8MaxBytes("설문 제목", surveyTitle, 200);
        validateUtf8MaxBytes("설문 목적", str(paramMap.get("surveyPurpose")), 1000);
        validateUtf8MaxBytes("시스템명", systemNm, 100);
        validateUtf8MaxBytes("담당 부서/팀명", str(paramMap.get("deptTeamNm")), 100);
        validateUtf8MaxBytes("설문 대상 범위", str(paramMap.get("targetScope")), 200);
        validateUtf8MaxBytes("익명/개인정보 방침", str(paramMap.get("anonPolicy")), 500);
        validateUtf8MaxBytes("문의처", str(paramMap.get("contactInfo")), 200);
        validateUtf8MaxBytes("시스템 사용 전 업무 방식", str(paramMap.get("legacyWorkMethod")), 300);
        validateUtf8MaxBytes("Q9 대상 업무명", str(paramMap.get("targetWorkNm")), 200);
        validateUtf8MaxBytes("Q1 커스텀 부서 목록", str(paramMap.get("deptOptText")), 2000);
        validateUtf8MaxBytes("Q2 주요 직무 목록", str(paramMap.get("jobOptText")), 2000);
        validateUtf8MaxBytes("Q6 대상 업무/기능 목록", str(paramMap.get("funcOptText")), 2000);

        String statusCd = str(paramMap.get("statusCd"));
        if (!STATUS_OPEN.equals(statusCd) && !STATUS_CLOSED.equals(statusCd)) {
            statusCd = STATUS_OPEN;
        }
        String useYn = "N".equals(str(paramMap.get("useYn"))) ? "N" : "Y";
        String useOrgDeptYn = "N".equals(str(paramMap.get("useOrgDeptYn"))) ? "N" : "Y";
        String anonYn = "Y".equals(str(paramMap.get("anonYn"))) ? "Y" : "N";
        String aiSecYn = "Y".equals(str(paramMap.get("aiSecYn"))) ? "Y" : "N";
        String startDt = normalizeDateYmd(str(paramMap.get("startDt")), "설문 시작일");
        String endDt = normalizeDateYmd(str(paramMap.get("endDt")), "설문 종료일");
        if (!startDt.isEmpty() && !endDt.isEmpty() && startDt.compareTo(endDt) > 0) {
            throw new IllegalArgumentException("설문 종료일은 시작일보다 빠를 수 없습니다.");
        }

        Map<String, Object> saveParam = new HashMap<>();
        saveParam.put("surveyTitle", surveyTitle);
        saveParam.put("surveyPurpose", str(paramMap.get("surveyPurpose")));
        saveParam.put("systemNm", systemNm);
        saveParam.put("deptTeamNm", str(paramMap.get("deptTeamNm")));
        saveParam.put("targetScope", str(paramMap.get("targetScope")));
        saveParam.put("anonPolicy", str(paramMap.get("anonPolicy")));
        saveParam.put("estTimeTxt", defaultIfEmpty(str(paramMap.get("estTimeTxt")), "약 5~10분 내외"));
        saveParam.put("contactInfo", str(paramMap.get("contactInfo")));
        saveParam.put("legacyWorkMethod", str(paramMap.get("legacyWorkMethod")));
        saveParam.put("targetWorkNm", defaultIfEmpty(str(paramMap.get("targetWorkNm")), "담당 핵심 업무"));
        saveParam.put("useOrgDeptYn", useOrgDeptYn);
        saveParam.put("deptOptText", str(paramMap.get("deptOptText")));
        saveParam.put("jobOptText", str(paramMap.get("jobOptText")));
        saveParam.put("funcOptText", str(paramMap.get("funcOptText")));
        saveParam.put("anonYn", anonYn);
        saveParam.put("aiSecYn", aiSecYn);
        saveParam.put("startDt", startDt);
        saveParam.put("endDt", endDt);
        saveParam.put("statusCd", statusCd);
        saveParam.put("useYn", useYn);
        saveParam.put("userId", defaultIfEmpty(str(paramMap.get("userId")), "SYSTEM"));
        saveParam.put("pgmId", defaultIfEmpty(str(paramMap.get("pgmId")), "SV0102M01"));

        String surveyId = str(paramMap.get("surveyId"));
        String mode = str(paramMap.get("actionType"));
        int affected;

        if ("C".equals(mode) || surveyId.isEmpty()) {
            if (surveyId.isEmpty()) {
                surveyId = sv01Mapper.selectNextSurveyId(saveParam);
            } else {
                Map<String, Object> dupCheck = new HashMap<>();
                dupCheck.put("surveyId", surveyId);
                if (sv01Mapper.selectSurveyCount(dupCheck) > 0) {
                    throw new IllegalStateException("이미 존재하는 설문 ID입니다: " + surveyId);
                }
            }
            saveParam.put("surveyId", surveyId);
            affected = sv01Mapper.insertSurveyConfig(saveParam);
        } else {
            Map<String, Object> existCheck = new HashMap<>();
            existCheck.put("surveyId", surveyId);
            if (sv01Mapper.selectSurveyCount(existCheck) == 0) {
                throw new IllegalStateException("수정할 설문 설정을 찾을 수 없습니다: " + surveyId);
            }
            saveParam.put("surveyId", surveyId);
            affected = sv01Mapper.updateSurveyConfig(saveParam);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("affected", affected);
        result.put("surveyId", surveyId);
        return result;
    }

    @Override
    public int updateSurveyStatus(Map<String, Object> paramMap) {
        String surveyId = str(paramMap.get("surveyId"));
        String statusCd = str(paramMap.get("statusCd"));
        if (surveyId.isEmpty()) {
            throw new IllegalArgumentException("설문 ID가 누락되었습니다.");
        }
        if (!STATUS_OPEN.equals(statusCd) && !STATUS_CLOSED.equals(statusCd)) {
            throw new IllegalArgumentException("유효하지 않은 상태 코드입니다. (OPEN 또는 CLOSED)");
        }

        // [Final Pre-Check] 대상 설문 존재 여부 실시간 확인
        Map<String, Object> checkParam = new HashMap<>();
        checkParam.put("surveyId", surveyId);
        if (sv01Mapper.selectSurveyCount(checkParam) == 0) {
            throw new IllegalStateException("대상 설문을 찾을 수 없습니다.");
        }

        Map<String, Object> updateParam = new HashMap<>();
        updateParam.put("surveyId", surveyId);
        updateParam.put("statusCd", statusCd);
        updateParam.put("userId", defaultIfEmpty(str(paramMap.get("userId")), "SYSTEM"));
        updateParam.put("pgmId", defaultIfEmpty(str(paramMap.get("pgmId")), "SV0102M01"));
        return sv01Mapper.updateSurveyStatus(updateParam);
    }

    @Override
    public Map<String, Object> selectSurveyAnalytics(Map<String, Object> paramMap) {
        Map<String, Object> result = new LinkedHashMap<>();

        String surveyId = str(paramMap.get("surveyId"));
        if (surveyId.isEmpty()) {
            List<Map<String, Object>> allList = sv01Mapper.selectSurveyList(new HashMap<String, Object>());
            if (allList != null && !allList.isEmpty()) {
                surveyId = str(allList.get(0).get("surveyId"));
            }
        }
        if (surveyId.isEmpty()) {
            result.put("totalCount", 0);
            result.put("summary", Collections.emptyMap());
            result.put("responseList", Collections.emptyList());
            return result;
        }

        Map<String, Object> queryParam = new HashMap<>();
        queryParam.put("surveyId", surveyId);
        queryParam.put("q1Dept", str(paramMap.get("q1Dept")));
        queryParam.put("q2Job", str(paramMap.get("q2Job")));
        queryParam.put("q4Freq", str(paramMap.get("q4Freq")));
        queryParam.put("channelCd", str(paramMap.get("channelCd")));

        Map<String, Object> surveyInfo = sv01Mapper.selectSurveyInfo(queryParam);
        List<Map<String, Object>> rows = sv01Mapper.selectSurveyResponseList(queryParam);
        if (rows == null) {
            rows = Collections.emptyList();
        }
        int totalCount = rows.size();
        int totalParticipateCnt = sv01Mapper.selectTotalParticipateCount(queryParam);
        int targetCnt = sv01Mapper.selectSurveyTargetTotalCount(queryParam);

        // 1. KPI 요약 지표 계산
        int activeUserCnt = 0;        // Q4 주 1회 이상 (DAILY, W2_4, W1)
        int neverUserCnt = 0;         // Q4 전혀 사용하지 않음
        int unrelatedNeverCnt = 0;    // Q8 중 '담당 업무와 무관함'(UNRELATED) 선택자
        int q9ValidCnt = 0;           // Q9 '비교 불가'(NA) 제외 유효 응답자
        int q9ReducedCnt = 0;         // Q9 시간 단축(DOWN50, DOWN20, DOWN1)
        int q9WeeklyValidCnt = 0;     // Q9-1 주간 소요 시간 '비교 불가'(NA) 제외 유효 응답자
        int q9WeeklySavedCnt = 0;     // Q9-1 주간 소요 시간 단축(SAVE5H/SAVE2_5H/SAVE1_2H/SAVE_LT1H)
        int q16FollowupValidDenom = 0;
        List<Double> q13Scores = new ArrayList<>();
        int q13Top2Cnt = 0;           // Q13 4~5점 (Top-2 Box)

        // 단일/다중 빈도 맵
        Map<String, Integer> q1DeptMap = new LinkedHashMap<>();
        Map<String, Integer> q2JobMap = new LinkedHashMap<>();
        Map<String, Integer> q3TenureMap = initOrderedCountMap(
                "LT1Y", "1_3Y", "3_5Y", "5_10Y", "GE10Y", "NO_RESP");
        Map<String, Integer> q4FreqMap = initOrderedCountMap(
                "DAILY", "W2_4", "W1", "M1_3", "RARE", "NEVER");
        Map<String, Integer> q5PeriodMap = initOrderedCountMap(
                "LT1M", "1_3M", "3_6M", "6_12M", "GE1Y");
        Map<String, Integer> q6FuncMap = new LinkedHashMap<>();
        Map<String, Integer> q7EnvMap = initOrderedCountMap("PC", "MOBILE", "BOTH", "ETC");
        Map<String, Integer> q8ReasonMap = initOrderedCountMap(
                "UNRELATED", "LEGACY_HABIT", "NO_GUIDE", "FIT_GAP", "ERROR_ACCESS", "ETC");
        Map<String, Integer> q9TimeMap = initOrderedCountMap(
                "DOWN50", "DOWN20", "DOWN1", "SAME", "UP", "NA");
        Map<String, Integer> q9WeeklyMap = initOrderedCountMap(
                "SAVE5H", "SAVE2_5H", "SAVE1_2H", "SAVE_LT1H", "SAME", "UP", "NA");
        Map<String, Integer> q16FollowupMap = initOrderedCountMap(
                "DIRECT", "MSG", "NONE");
        Map<String, Integer> q13DistMap = initOrderedCountMap("5", "4", "3", "2", "1");
        Map<String, Integer> q14PainMap = initOrderedCountMap(
                "PERF_ERR", "COMPLEX_UI", "PROC_GAP", "INTEGRATION", "SEARCH_GAP",
                "AUTH_ADMIN", "EDU_MANUAL", "NO_PAIN", "ETC");
        Map<String, Integer> q15PriorityMap = initOrderedCountMap(
                "PERF", "UI", "NEW_FUNC", "INTEGRATION", "EDU", "ETC");
        Map<String, Integer> qAiRagFuncMap = initOrderedCountMap(
                "ERP_GUIDE", "DOC_SEARCH", "TECH_DRAWING", "DATA_QA",
                "TROUBLE_CASE", "DOC_DRAFT", "EXCEL_SUMMARY", "NONE", "ETC");
        Map<String, Integer> qAiEmbedDocMap = initOrderedCountMap(
                "ERP_MANUAL", "COMPANY_RULE", "DESIGN_BOM", "QUALITY_ISSUE",
                "SALES_COST", "PROD_WORK", "NONE", "ETC");

        // 교차분석: 사용빈도 그룹(핵심: DAILY/W2_4/W1 vs 간헐: M1_3/RARE)별 Q14 불편사항 및 Q13 만족도
        Map<String, Integer> crossCorePainMap = initOrderedCountMap(
                "PERF_ERR", "COMPLEX_UI", "PROC_GAP", "INTEGRATION", "SEARCH_GAP",
                "AUTH_ADMIN", "EDU_MANUAL", "NO_PAIN", "ETC");
        Map<String, Integer> crossIntermittentPainMap = initOrderedCountMap(
                "PERF_ERR", "COMPLEX_UI", "PROC_GAP", "INTEGRATION", "SEARCH_GAP",
                "AUTH_ADMIN", "EDU_MANUAL", "NO_PAIN", "ETC");
        int crossCoreCnt = 0;
        int crossIntermittentCnt = 0;
        List<Double> crossCoreSat = new ArrayList<>();
        List<Double> crossIntermittentSat = new ArrayList<>();

        // Q10-1~6, Q12-1~4 척도별 누적
        String[] q10Keys = {"q101", "q102", "q103", "q104", "q105", "q106"};
        String[] q12Keys = {"q121", "q122", "q123", "q124"};
        Map<String, List<Double>> scaleScores = new LinkedHashMap<>();
        Map<String, Integer> scaleNaCnt = new LinkedHashMap<>();
        for (String k : q10Keys) {
            scaleScores.put(k, new ArrayList<Double>());
            scaleNaCnt.put(k, 0);
        }
        for (String k : q12Keys) {
            scaleScores.put(k, new ArrayList<Double>());
            scaleNaCnt.put(k, 0);
        }

        int q5ValidDenom = 0;
        int q6ValidDenom = 0;
        int q7ValidDenom = 0;
        int q8ValidDenom = 0;
        int q14ValidDenom = 0;
        int q15ValidDenom = 0;
        int qAiRagValidDenom = 0;
        int qAiEmbedValidDenom = 0;

        for (Map<String, Object> row : rows) {
            String q1 = defaultIfEmpty(str(row.get("q1Dept")), "NO_RESP");
            inc(q1DeptMap, q1);

            String q2 = defaultIfEmpty(str(row.get("q2Job")), "NO_RESP");
            inc(q2JobMap, q2);

            String q3 = defaultIfEmpty(str(row.get("q3Tenure")), "NO_RESP");
            inc(q3TenureMap, q3);

            String q4 = str(row.get("q4Freq"));
            if (!q4.isEmpty()) {
                inc(q4FreqMap, q4);
            }
            boolean isNever = FREQ_NEVER.equals(q4);
            boolean isCore = ACTIVE_FREQ_SET.contains(q4);
            boolean isIntermittent = "M1_3".equals(q4) || "RARE".equals(q4);
            if (isCore) {
                activeUserCnt++;
                crossCoreCnt++;
            } else if (isIntermittent) {
                crossIntermittentCnt++;
            } else if (isNever) {
                neverUserCnt++;
            }

            // Q8
            String q8Raw = str(row.get("q8Reasons"));
            if (!q8Raw.isEmpty()) {
                q8ValidDenom++;
                List<String> reasons = splitPipe(q8Raw);
                for (String r : reasons) {
                    inc(q8ReasonMap, r);
                    if ("UNRELATED".equals(r)) {
                        unrelatedNeverCnt++;
                    }
                }
            }

            // Q16-1 전산실 후속 협의 의향 (기명 설문 전 응답자 공통)
            String q16Followup = str(row.get("q16FollowupYn"));
            if (!q16Followup.isEmpty()) {
                q16FollowupValidDenom++;
                inc(q16FollowupMap, q16Followup);
            }

            // Q17 생성형 AI RAG 희망 기능 (전 직원 공통, Q4=NEVER 포함)
            String qAiRagRaw = str(row.get("qAiRagFuncs"));
            if (!qAiRagRaw.isEmpty()) {
                qAiRagValidDenom++;
                for (String af : splitPipe(qAiRagRaw)) {
                    inc(qAiRagFuncMap, af);
                }
            }

            // Q18 RAG 우선 임베딩 사내 자료 (전 직원 공통, Q4=NEVER 포함)
            String qAiEmbedRaw = str(row.get("qAiEmbedDocs"));
            if (!qAiEmbedRaw.isEmpty()) {
                qAiEmbedValidDenom++;
                for (String ad : splitPipe(qAiEmbedRaw)) {
                    inc(qAiEmbedDocMap, ad);
                }
            }

            if (isNever) {
                continue;
            }

            // Q5
            String q5 = str(row.get("q5Period"));
            if (!q5.isEmpty()) {
                q5ValidDenom++;
                inc(q5PeriodMap, q5);
            }

            // Q6 (다중)
            String q6Raw = str(row.get("q6Funcs"));
            if (!q6Raw.isEmpty()) {
                q6ValidDenom++;
                for (String f : splitPipe(q6Raw)) {
                    inc(q6FuncMap, f);
                }
            }

            // Q7
            String q7 = str(row.get("q7Env"));
            if (!q7.isEmpty()) {
                q7ValidDenom++;
                inc(q7EnvMap, q7);
            }

            // Q9
            String q9 = str(row.get("q9TimeChg"));
            if (!q9.isEmpty()) {
                inc(q9TimeMap, q9);
                if (!"NA".equals(q9)) {
                    q9ValidCnt++;
                    if ("DOWN50".equals(q9) || "DOWN20".equals(q9) || "DOWN1".equals(q9)) {
                        q9ReducedCnt++;
                    }
                }
            }

            // Q9-1 주간 소요 시간 변화
            String q9Weekly = str(row.get("q9WeeklyChg"));
            if (!q9Weekly.isEmpty()) {
                inc(q9WeeklyMap, q9Weekly);
                if (!"NA".equals(q9Weekly)) {
                    q9WeeklyValidCnt++;
                    if ("SAVE5H".equals(q9Weekly) || "SAVE2_5H".equals(q9Weekly)
                            || "SAVE1_2H".equals(q9Weekly) || "SAVE_LT1H".equals(q9Weekly)) {
                        q9WeeklySavedCnt++;
                    }
                }
            }

            // Q10-1~6
            for (String k : q10Keys) {
                collectScale(str(row.get(k)), scaleScores.get(k), scaleNaCnt, k);
            }

            // Q12-1~4
            for (String k : q12Keys) {
                collectScale(str(row.get(k)), scaleScores.get(k), scaleNaCnt, k);
            }

            // Q13
            String q13 = str(row.get("q13Satisfaction"));
            if (!q13.isEmpty()) {
                inc(q13DistMap, q13);
                try {
                    double score = Double.parseDouble(q13);
                    q13Scores.add(score);
                    if (score >= 4.0) {
                        q13Top2Cnt++;
                    }
                    if (isCore) {
                        crossCoreSat.add(score);
                    } else if (isIntermittent) {
                        crossIntermittentSat.add(score);
                    }
                } catch (NumberFormatException ignored) {
                    // ignore invalid numeric
                }
            }

            // Q14 (최대 2개 다중)
            String q14Raw = str(row.get("q14Pains"));
            if (!q14Raw.isEmpty()) {
                q14ValidDenom++;
                for (String p : splitPipe(q14Raw)) {
                    inc(q14PainMap, p);
                    if (isCore) {
                        inc(crossCorePainMap, p);
                    } else if (isIntermittent) {
                        inc(crossIntermittentPainMap, p);
                    }
                }
            }

            // Q15
            String q15 = str(row.get("q15Priority"));
            if (!q15.isEmpty()) {
                q15ValidDenom++;
                inc(q15PriorityMap, q15);
            }
        }

        // KPI 요약 조립
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalCount", totalCount);
        summary.put("totalParticipateCnt", totalParticipateCnt);
        summary.put("targetCnt", targetCnt);
        summary.put("targetResponseRate", pct(totalParticipateCnt, targetCnt));
        summary.put("smallSampleWarning", totalCount > 0 && totalCount < SMALL_GROUP_THRESHOLD);
        summary.put("activeUserCnt", activeUserCnt);
        summary.put("activeUserRate", pct(activeUserCnt, totalCount));
        summary.put("neverUserCnt", neverUserCnt);
        summary.put("unrelatedCnt", unrelatedNeverCnt);
        int effectiveTargetCnt = Math.max(0, totalCount - unrelatedNeverCnt);
        summary.put("effectiveActiveRate", pct(activeUserCnt, effectiveTargetCnt));
        summary.put("q9ValidCnt", q9ValidCnt);
        summary.put("q9ReducedCnt", q9ReducedCnt);
        summary.put("q9ReducedRate", pct(q9ReducedCnt, q9ValidCnt));
        summary.put("q9WeeklyValidCnt", q9WeeklyValidCnt);
        summary.put("q9WeeklySavedCnt", q9WeeklySavedCnt);
        summary.put("q9WeeklySavedRate", pct(q9WeeklySavedCnt, q9WeeklyValidCnt));
        summary.put("q16FollowupDirectCnt", q16FollowupMap.get("DIRECT"));
        summary.put("q16FollowupMsgCnt", q16FollowupMap.get("MSG"));
        summary.put("q13ValidCnt", q13Scores.size());
        summary.put("q13Avg", round2(avg(q13Scores)));
        summary.put("q13StdDev", round2(stdDev(q13Scores)));
        summary.put("q13Top2Cnt", q13Top2Cnt);
        summary.put("q13Top2Rate", pct(q13Top2Cnt, q13Scores.size()));

        // 교차분석 요약
        Map<String, Object> crossAnalysis = new LinkedHashMap<>();
        crossAnalysis.put("coreCnt", crossCoreCnt);
        crossAnalysis.put("intermittentCnt", crossIntermittentCnt);
        crossAnalysis.put("coreSatAvg", round2(avg(crossCoreSat)));
        crossAnalysis.put("intermittentSatAvg", round2(avg(crossIntermittentSat)));
        crossAnalysis.put("corePainList", toFreqList(crossCorePainMap, crossCoreCnt, false));
        crossAnalysis.put("intermittentPainList", toFreqList(crossIntermittentPainMap, crossIntermittentCnt, false));

        // 척도 통계 리스트 조립
        List<Map<String, Object>> q10Stats = new ArrayList<>();
        for (String k : q10Keys) {
            q10Stats.add(buildScaleStat(k, scaleScores.get(k), scaleNaCnt.get(k)));
        }
        List<Map<String, Object>> q12Stats = new ArrayList<>();
        for (String k : q12Keys) {
            q12Stats.add(buildScaleStat(k, scaleScores.get(k), scaleNaCnt.get(k)));
        }

        // 필터 선택지용 부서/직무 목록 (설문 대상자 지정 시 대상자 소속부서 우선 자동 설정)
        List<String> deptFilterOptions = surveyInfo != null
                ? resolveTargetDeptOptions(queryParam, targetCnt, surveyInfo, str(paramMap.get("coCd")))
                : Collections.<String>emptyList();
        List<String> jobFilterOptions = surveyInfo != null
                ? splitLines(str(surveyInfo.get("jobOptText")))
                : Collections.<String>emptyList();

        result.put("surveyInfo", surveyInfo);
        result.put("summary", summary);
        result.put("q1DeptList", toFreqList(q1DeptMap, totalCount, true));
        result.put("q2JobList", toFreqList(q2JobMap, totalCount, true));
        result.put("q3TenureList", toFreqList(q3TenureMap, totalCount, false));
        result.put("q4FreqList", toFreqList(q4FreqMap, totalCount, false));
        result.put("q5PeriodList", toFreqList(q5PeriodMap, q5ValidDenom, false));
        result.put("q6FuncList", toFreqList(q6FuncMap, q6ValidDenom, false));
        result.put("q7EnvList", toFreqList(q7EnvMap, q7ValidDenom, false));
        result.put("q8ReasonList", toFreqList(q8ReasonMap, q8ValidDenom, false));
        result.put("q9TimeList", buildQ9List(q9TimeMap, totalCount, q9ValidCnt));
        result.put("q9WeeklyList", buildQ9List(q9WeeklyMap, totalCount, q9WeeklyValidCnt));
        result.put("q10Stats", q10Stats);
        result.put("q12Stats", q12Stats);
        result.put("q13DistList", toFreqList(q13DistMap, q13Scores.size(), false));
        result.put("q14PainList", toFreqList(q14PainMap, q14ValidDenom, false));
        result.put("q15PriorityList", toFreqList(q15PriorityMap, q15ValidDenom, false));
        result.put("q16FollowupList", toFreqList(q16FollowupMap, q16FollowupValidDenom, false));
        result.put("qAiRagFuncList", toFreqList(qAiRagFuncMap, qAiRagValidDenom, false));
        result.put("qAiEmbedDocList", toFreqList(qAiEmbedDocMap, qAiEmbedValidDenom, false));
        result.put("crossAnalysis", crossAnalysis);
        result.put("deptFilterOptions", deptFilterOptions);
        result.put("jobFilterOptions", jobFilterOptions);
        if (surveyInfo != null && "Y".equals(str(surveyInfo.get("anonYn")))) {
            for (Map<String, Object> r : rows) {
                r.remove("respUserId");
                r.remove("respUserNm");
                r.remove("respDeptId");
                r.remove("respDeptNm");
                r.remove("respLevelNm");
                r.remove("submitDttm");
            }
        }
        result.put("responseList", rows);
        return result;
    }

    @Override
    public Map<String, Object> selectSurveyTargetList(Map<String, Object> paramMap) {
        Map<String, Object> result = new LinkedHashMap<>();
        String surveyId = str(paramMap.get("surveyId"));
        if (surveyId.isEmpty()) {
            result.put("summary", Collections.emptyMap());
            result.put("deptSummaryList", Collections.emptyList());
            result.put("targetList", Collections.emptyList());
            result.put("deptList", Collections.emptyList());
            return result;
        }

        // 1) 전체 대상자 기준 요약 및 부서별 응답률 집계
        Map<String, Object> allParam = new HashMap<>();
        allParam.put("surveyId", surveyId);
        List<Map<String, Object>> allTargets = sv01Mapper.selectSurveyTargetList(allParam);
        if (allTargets == null) {
            allTargets = Collections.emptyList();
        }

        int totalTargetCnt = allTargets.size();
        int participatedCnt = 0;
        int viewedCnt = 0;
        int viewedNotPartCnt = 0;
        Map<String, int[]> deptCountMap = new LinkedHashMap<>();
        for (Map<String, Object> t : allTargets) {
            boolean done = "Y".equals(str(t.get("participatedYn")));
            boolean viewed = "Y".equals(str(t.get("viewedYn"))) || done;
            if (done) {
                participatedCnt++;
            }
            if (viewed) {
                viewedCnt++;
                if (!done) {
                    viewedNotPartCnt++;
                }
            }
            String deptNm = defaultIfEmpty(str(t.get("deptNm")), "미지정");
            int[] arr = deptCountMap.get(deptNm);
            if (arr == null) {
                arr = new int[] { 0, 0, 0 };
                deptCountMap.put(deptNm, arr);
            }
            arr[0]++;
            if (done) {
                arr[1]++;
            }
            if (viewed) {
                arr[2]++;
            }
        }
        int unparticipatedCnt = totalTargetCnt - participatedCnt;
        int unviewedCnt = totalTargetCnt - viewedCnt;

        List<Map<String, Object>> deptSummaryList = new ArrayList<>();
        for (Map.Entry<String, int[]> e : deptCountMap.entrySet()) {
            int tot = e.getValue()[0];
            int done = e.getValue()[1];
            int vCnt = e.getValue()[2];
            Map<String, Object> dMap = new LinkedHashMap<>();
            dMap.put("deptNm", e.getKey());
            dMap.put("targetCnt", tot);
            dMap.put("viewedCnt", vCnt);
            dMap.put("viewRate", pct(vCnt, tot));
            dMap.put("participatedCnt", done);
            dMap.put("unparticipatedCnt", tot - done);
            dMap.put("responseRate", pct(done, tot));
            deptSummaryList.add(dMap);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("targetCnt", totalTargetCnt);
        summary.put("viewedCnt", viewedCnt);
        summary.put("viewedNotPartCnt", viewedNotPartCnt);
        summary.put("unviewedCnt", unviewedCnt);
        summary.put("viewRate", pct(viewedCnt, totalTargetCnt));
        summary.put("participatedCnt", participatedCnt);
        summary.put("unparticipatedCnt", unparticipatedCnt);
        summary.put("responseRate", pct(participatedCnt, totalTargetCnt));

        // 2) 필터 조건 적용된 대상자 목록
        Map<String, Object> filterParam = new HashMap<>();
        filterParam.put("surveyId", surveyId);
        filterParam.put("deptId", str(paramMap.get("deptId")));
        filterParam.put("partStatus", str(paramMap.get("partStatus")));
        filterParam.put("searchNm", str(paramMap.get("searchNm")));
        List<Map<String, Object>> targetList = sv01Mapper.selectSurveyTargetList(filterParam);

        // 3) 조직도 활성 부서 목록
        Map<String, Object> deptParam = new HashMap<>();
        deptParam.put("coCd", defaultIfEmpty(str(paramMap.get("coCd")), "GUN"));
        List<Map<String, Object>> deptList = sv01Mapper.selectTargetDeptList(deptParam);

        result.put("summary", summary);
        result.put("deptSummaryList", deptSummaryList);
        result.put("targetList", targetList != null ? targetList : Collections.emptyList());
        result.put("deptList", deptList != null ? deptList : Collections.emptyList());
        return result;
    }

    @Override
    public List<Map<String, Object>> selectCandidateUserList(Map<String, Object> paramMap) {
        String surveyId = str(paramMap.get("surveyId"));
        if (surveyId.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, Object> query = new HashMap<>();
        query.put("surveyId", surveyId);
        query.put("deptId", str(paramMap.get("deptId")));
        query.put("searchNm", str(paramMap.get("searchNm")));
        List<Map<String, Object>> list = sv01Mapper.selectCandidateUserList(query);
        return list != null ? list : Collections.emptyList();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> addSurveyTargets(Map<String, Object> paramMap) {
        String surveyId = str(paramMap.get("surveyId"));
        String mode = str(paramMap.get("mode"));
        String userId = defaultIfEmpty(str(paramMap.get("userId")), "SYSTEM");
        String pgmId = defaultIfEmpty(str(paramMap.get("pgmId")), "SV0102M01");
        String rmk = str(paramMap.get("rmk"));

        if (surveyId.isEmpty()) {
            throw new IllegalArgumentException("설문 ID가 누락되었습니다.");
        }
        // [Final Pre-Check] 설문 존재 확인
        Map<String, Object> checkParam = new HashMap<>();
        checkParam.put("surveyId", surveyId);
        if (sv01Mapper.selectSurveyCount(checkParam) == 0) {
            throw new IllegalStateException("존재하지 않는 설문입니다.");
        }

        validateUtf8MaxBytes("비고", rmk, 300);

        int addedCount = 0;
        if ("ALL".equals(mode)) {
            Map<String, Object> scopeParam = new HashMap<>();
            scopeParam.put("surveyId", surveyId);
            scopeParam.put("scope", "ALL");
            scopeParam.put("rmk", rmk);
            scopeParam.put("userId", userId);
            scopeParam.put("pgmId", pgmId);
            addedCount = sv01Mapper.insertSurveyTargetsByScope(scopeParam);
        } else if ("DEPT".equals(mode)) {
            String deptId = str(paramMap.get("deptId"));
            if (deptId.isEmpty()) {
                throw new IllegalArgumentException("일괄 추가할 부서를 선택해 주세요.");
            }
            Map<String, Object> scopeParam = new HashMap<>();
            scopeParam.put("surveyId", surveyId);
            scopeParam.put("scope", "DEPT");
            scopeParam.put("deptId", deptId);
            scopeParam.put("rmk", rmk);
            scopeParam.put("userId", userId);
            scopeParam.put("pgmId", pgmId);
            addedCount = sv01Mapper.insertSurveyTargetsByScope(scopeParam);
        } else if ("USERS".equals(mode)) {
            Object rawUsers = paramMap.get("userIds");
            List<String> userIds = new ArrayList<>();
            if (rawUsers instanceof List) {
                for (Object o : (List<Object>) rawUsers) {
                    String uid = str(o);
                    if (!uid.isEmpty() && !userIds.contains(uid)) {
                        userIds.add(uid);
                    }
                }
            }
            if (userIds.isEmpty()) {
                throw new IllegalArgumentException("추가할 대상자를 1명 이상 선택해 주세요.");
            }
            for (String targetUid : userIds) {
                Map<String, Object> mParam = new HashMap<>();
                mParam.put("surveyId", surveyId);
                mParam.put("targetUserId", targetUid);
                mParam.put("rmk", rmk);
                mParam.put("userId", userId);
                mParam.put("pgmId", pgmId);
                addedCount += sv01Mapper.mergeSurveyTarget(mParam);
            }
        } else {
            throw new IllegalArgumentException("유효하지 않은 대상자 지정 방식입니다. (ALL / DEPT / USERS)");
        }

        Map<String, Object> res = new HashMap<>();
        res.put("addedCount", addedCount);
        res.put("totalTargetCnt", sv01Mapper.selectSurveyTargetTotalCount(checkParam));
        return res;
    }

    @Override
    @SuppressWarnings("unchecked")
    public int deleteSurveyTargets(Map<String, Object> paramMap) {
        String surveyId = str(paramMap.get("surveyId"));
        if (surveyId.isEmpty()) {
            throw new IllegalArgumentException("설문 ID가 누락되었습니다.");
        }
        Object rawUsers = paramMap.get("userIds");
        List<String> userIds = new ArrayList<>();
        if (rawUsers instanceof List) {
            for (Object o : (List<Object>) rawUsers) {
                String uid = str(o);
                if (!uid.isEmpty() && !userIds.contains(uid)) {
                    userIds.add(uid);
                }
            }
        }
        if (userIds.isEmpty()) {
            throw new IllegalArgumentException("제외할 대상자를 1명 이상 선택해 주세요.");
        }

        // [Final Pre-Check] 이미 설문에 참여한 사용자는 제외 불가
        for (String targetUid : userIds) {
            Map<String, Object> partChk = new HashMap<>();
            partChk.put("surveyId", surveyId);
            partChk.put("userId", targetUid);
            if (sv01Mapper.selectParticipateCount(partChk) > 0) {
                throw new IllegalStateException("이미 설문에 참여한 대상자(" + targetUid + ")는 명단에서 제외할 수 없습니다.");
            }
        }

        int deleted = 0;
        for (String targetUid : userIds) {
            Map<String, Object> delParam = new HashMap<>();
            delParam.put("surveyId", surveyId);
            delParam.put("targetUserId", targetUid);
            deleted += sv01Mapper.deleteSurveyTarget(delParam);
        }
        return deleted;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> sendSurveyKakao(Map<String, Object> paramMap) {
        String surveyId = str(paramMap.get("surveyId"));
        String senderId = defaultIfEmpty(str(paramMap.get("userId")), "SYSTEM");
        String coCd = defaultIfEmpty(str(paramMap.get("coCd")), "GUN");

        if (surveyId.isEmpty()) {
            throw new IllegalArgumentException("설문 ID가 누락되었습니다.");
        }

        // [Final Pre-Check 1] 설문 실시간 상태 확인 (마감·미사용 설문 발송 차단)
        Map<String, Object> checkParam = new HashMap<>();
        checkParam.put("surveyId", surveyId);
        Map<String, Object> surveyInfo = sv01Mapper.selectSurveyInfo(checkParam);
        if (surveyInfo == null || !"Y".equals(str(surveyInfo.get("useYn")))) {
            throw new IllegalStateException("존재하지 않거나 사용 중지된 설문입니다.");
        }
        if (!STATUS_OPEN.equals(str(surveyInfo.get("statusCd")))) {
            throw new IllegalStateException("마감된 설문에는 카카오톡 알림을 발송할 수 없습니다.");
        }
        if ("EXPIRED".equals(resolvePeriodState(surveyInfo))) {
            throw new IllegalStateException("설문 기간(" + str(surveyInfo.get("endDt")) + " 마감)이 종료되어 카카오톡 알림을 발송할 수 없습니다.");
        }

        if (kakao10009Sender == null || kakao10009MessageBuilder == null) {
            throw new IllegalStateException("카카오톡 알림톡 발송 모듈이 구성되어 있지 않습니다.");
        }

        // [Final Pre-Check 2] 발송 대상자 선택 확인
        Object rawUsers = paramMap.get("userIds");
        List<String> userIds = new ArrayList<>();
        if (rawUsers instanceof List) {
            for (Object o : (List<Object>) rawUsers) {
                String uid = str(o);
                if (!uid.isEmpty() && !userIds.contains(uid)) {
                    userIds.add(uid);
                }
            }
        }
        if (userIds.isEmpty()) {
            throw new IllegalArgumentException("카카오톡을 발송할 대상자를 1명 이상 선택해 주세요.");
        }

        // 템플릿 10009(TMPLATDIV06) 메시지 조립 (설문 기간·마감일 포함)
        String surveyTitle = defaultIfEmpty(str(surveyInfo.get("surveyTitle")), "설문조사");
        String systemNm = defaultIfEmpty(str(surveyInfo.get("systemNm")), "GBS ERP");
        String deptTeamNm = defaultIfEmpty(str(surveyInfo.get("deptTeamNm")), "담당부서");
        String estTimeTxt = defaultIfEmpty(str(surveyInfo.get("estTimeTxt")), "약 5~10분");
        String startDt = str(surveyInfo.get("startDt"));
        String endDt = str(surveyInfo.get("endDt"));
        String modeTxt = "Y".equals(str(surveyInfo.get("anonYn"))) ? "익명 보장" : "기명 설문";
        String periodTxt = formatKakaoPeriodText(startDt, endDt);

        String cnts = surveyTitle
                + (periodTxt.isEmpty() ? "" : (" | " + periodTxt))
                + " (소요: " + estTimeTxt + ", " + modeTxt + ")";
        Map<String, String> vars = kakao10009MessageBuilder.vars(
                "설문 참여",
                cnts,
                systemNm + " 설문조사",
                deptTeamNm,
                "설문 참여");
        String talkTitle = kakao10009MessageBuilder.talkTitle(vars);
        String bodyTmpl = kakao10009MessageBuilder.loadBody(coCd);
        String message = kakao10009MessageBuilder.render(bodyTmpl, vars);

        int successCount = 0;
        int failCount = 0;
        int noTelCount = 0;
        List<String> noTelUsers = new ArrayList<>();
        List<String> failUsers = new ArrayList<>();

        for (String targetUid : userIds) {
            Map<String, Object> qParam = new HashMap<>();
            qParam.put("surveyId", surveyId);
            qParam.put("targetUserId", targetUid);
            Map<String, Object> targetInfo = sv01Mapper.selectSurveyTargetForKakao(qParam);
            if (targetInfo == null) {
                failCount++;
                failUsers.add(targetUid + "(대상자 미등록)");
                continue;
            }

            String rcvNm = defaultIfEmpty(str(targetInfo.get("userNm")), targetUid);
            String mobile = str(targetInfo.get("telNo"));
            if (mobile.isEmpty()) {
                noTelCount++;
                noTelUsers.add(rcvNm);
                continue;
            }

            Kakao10009Sender.Result sendRes;
            if (kakaoSend) {
                sendRes = kakao10009Sender.send(mobile, talkTitle, message, surveyId, "SV01");
            } else {
                logger.info("[SV01 Kakao10009] kakaoSend=false: 실발송 생략, 이력만 기록: surveyId={}, targetId={}",
                        surveyId, targetUid);
                sendRes = kakao10009Sender.historyOnly();
            }

            if (sendRes != null && sendRes.getMessageId() != null && notificationHistorySvc != null) {
                Map<String, String> logParam = new HashMap<>();
                logParam.put("mssageId", sendRes.getMessageId());
                logParam.put("rcvId", targetUid);
                logParam.put("rcvNm", rcvNm);
                logParam.put("clntCd", "1");
                logParam.put("tmplatDiv", Kakao10009MessageBuilder.TMPLAT_DIV);
                logParam.put("sendgStatus", sendRes.getStatus());
                logParam.put("title", talkTitle);
                logParam.put("mssage", message);
                logParam.put("mobile", mobile);
                logParam.put("nameTo", rcvNm);
                logParam.put("creatId", senderId);
                logParam.put("creatPgm", "SV0102M01");
                logParam.put("todoNo", surveyId);
                logParam.put("todoDiv2CodeId", "SV01");
                notificationHistorySvc.save(logParam);
            }

            if (sendRes != null && sendRes.isOk()) {
                qParam.put("sendgStatus", "OK");
                sv01Mapper.updateTargetKakaoSendInfo(qParam);
                successCount++;
            } else {
                String st = (sendRes != null && !str(sendRes.getStatus()).isEmpty()) ? str(sendRes.getStatus()) : "ERROR";
                // 알림톡 수신 차단 등 업체 거부 응답 시에도 발송일시와 차단/오류 코드를 기록해 현황 화면에서 확인 가능하게 한다.
                if (sendRes != null && sendRes.isVendorRejected()) {
                    qParam.put("sendgStatus", st);
                    sv01Mapper.updateTargetKakaoSendInfo(qParam);
                }
                failCount++;
                failUsers.add(rcvNm + "(" + st + ")");
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalCount", userIds.size());
        result.put("successCount", successCount);
        result.put("failCount", failCount);
        result.put("noTelCount", noTelCount);
        result.put("noTelUsers", noTelUsers);
        result.put("failUsers", failUsers);
        result.put("dryRun", !kakaoSend);
        return result;
    }

    private List<String> resolveTargetDeptOptions(Map<String, Object> queryParam, int targetCnt,
                                                  Map<String, Object> surveyInfo, String coCd) {
        if (targetCnt > 0) {
            List<Map<String, Object>> targetDepts = sv01Mapper.selectSurveyTargetDeptList(queryParam);
            if (targetDepts != null && !targetDepts.isEmpty()) {
                List<String> options = new ArrayList<>();
                for (Map<String, Object> d : targetDepts) {
                    String deptNm = normalizeDeptNm(str(d.get("deptNm")));
                    if (!deptNm.isEmpty() && !options.contains(deptNm)) {
                        options.add(deptNm);
                    }
                }
                if (!options.isEmpty()) {
                    return options;
                }
            }
        }
        return resolveDeptOptions(surveyInfo, coCd);
    }

    private List<String> resolveDeptOptions(Map<String, Object> surveyInfo, String coCd) {
        List<String> options = new ArrayList<>();
        if ("Y".equals(str(surveyInfo.get("useOrgDeptYn")))) {
            Map<String, Object> deptParam = new HashMap<>();
            deptParam.put("coCd", defaultIfEmpty(coCd, "GUN"));
            List<Map<String, Object>> orgDepts = sv01Mapper.selectOrgDeptList(deptParam);
            if (orgDepts != null) {
                for (Map<String, Object> d : orgDepts) {
                    String deptNm = normalizeDeptNm(str(d.get("deptNm")));
                    if (!deptNm.isEmpty() && !isExcludedDept(deptNm) && !options.contains(deptNm)) {
                        options.add(deptNm);
                    }
                }
            }
        }
        // 조직도 부서가 없거나 연동 미사용인 경우 커스텀 부서 목록 사용
        if (options.isEmpty()) {
            for (String d : splitLines(str(surveyInfo.get("deptOptText")))) {
                String deptNm = normalizeDeptNm(d);
                if (!deptNm.isEmpty() && !isExcludedDept(deptNm) && !options.contains(deptNm)) {
                    options.add(deptNm);
                }
            }
        }
        // 설문 전용 추가 부서 보장 (중복 없이 추가)
        if (!options.contains("구매외주팀")) {
            options.add("구매외주팀");
        }
        return options;
    }

    private String normalizeDeptNm(String deptNm) {
        if (deptNm == null) {
            return "";
        }
        String trimmed = deptNm.trim();
        if ("S.PM팀".equals(trimmed)) {
            return "제조혁신팀";
        }
        return trimmed;
    }

    private boolean isExcludedDept(String deptNm) {
        if (deptNm == null) {
            return false;
        }
        String trimmed = deptNm.trim();
        return EXCLUDED_DEPT_SET.contains(trimmed) || trimmed.contains("실적관리용");
    }

    private void validateScale(String label, String val) {
        if (!VALID_SCALE_SET.contains(val)) {
            throw new IllegalArgumentException(label + " 항목의 척도를 선택해 주세요.");
        }
    }

    private String normalizeDateYmd(String raw, String fieldLabel) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        String v = raw.trim();
        if (v.matches("\\d{8}")) {
            v = v.substring(0, 4) + "-" + v.substring(4, 6) + "-" + v.substring(6, 8);
        }
        if (!v.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new IllegalArgumentException(fieldLabel + " 형식이 올바르지 않습니다. (YYYY-MM-DD)");
        }
        try {
            LocalDate.parse(v);
        } catch (Exception e) {
            throw new IllegalArgumentException(fieldLabel + "에 유효한 날짜를 입력해 주세요.");
        }
        return v;
    }

    private String resolvePeriodState(Map<String, Object> surveyInfo) {
        if (surveyInfo == null) {
            return "ACTIVE";
        }
        String today = LocalDate.now().toString();
        String startDt = str(surveyInfo.get("startDt"));
        String endDt = str(surveyInfo.get("endDt"));
        if (!startDt.isEmpty() && today.compareTo(startDt) < 0) {
            return "BEFORE";
        }
        if (!endDt.isEmpty() && today.compareTo(endDt) > 0) {
            return "EXPIRED";
        }
        return "ACTIVE";
    }

    private String formatKakaoPeriodText(String startDt, String endDt) {
        if (!startDt.isEmpty() && !endDt.isEmpty()) {
            return "설문기간: " + startDt + " ~ " + endDt + " 까지";
        }
        if (!endDt.isEmpty()) {
            return "마감일: " + endDt + " 까지";
        }
        if (!startDt.isEmpty()) {
            return "설문시작: " + startDt + " ~";
        }
        return "";
    }

    private boolean isNegativeScale(String val) {
        return "1".equals(val) || "2".equals(val);
    }

    /**
     * Tibero VARCHAR2(BYTE) 컬럼 한도 초과를 사전에 차단한다 (UTF-8 한글 1자 = 3바이트).
     */
    private void validateUtf8MaxBytes(String fieldLabel, String value, int maxBytes) {
        if (value == null || value.isEmpty()) {
            return;
        }
        int bytes = value.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > maxBytes) {
            int approxKor = maxBytes / 3;
            throw new IllegalArgumentException(
                    fieldLabel + " 입력 길이가 허용 크기(" + maxBytes + "바이트, 한글 약 " + approxKor
                            + "자)를 초과했습니다. (현재 " + bytes + "바이트)");
        }
    }

    private void collectScale(String raw, List<Double> scores, Map<String, Integer> naMap, String key) {
        if (raw.isEmpty()) {
            return;
        }
        if ("NA".equals(raw)) {
            naMap.put(key, naMap.get(key) + 1);
            return;
        }
        try {
            double v = Double.parseDouble(raw);
            if (v >= 1.0 && v <= 5.0) {
                scores.add(v);
            }
        } catch (NumberFormatException ignored) {
            // ignore
        }
    }

    private Map<String, Object> buildScaleStat(String key, List<Double> scores, int naCnt) {
        int validCnt = scores.size();
        int negCnt = 0;
        int midCnt = 0;
        int posCnt = 0;
        for (Double s : scores) {
            if (s <= 2.0) {
                negCnt++;
            } else if (s == 3.0) {
                midCnt++;
            } else {
                posCnt++;
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("validCnt", validCnt);
        m.put("naCnt", naCnt);
        m.put("avg", round2(avg(scores)));
        m.put("stdDev", round2(stdDev(scores)));
        m.put("negCnt", negCnt);
        m.put("negRate", pct(negCnt, validCnt));
        m.put("midCnt", midCnt);
        m.put("midRate", pct(midCnt, validCnt));
        m.put("posCnt", posCnt);
        m.put("posRate", pct(posCnt, validCnt));
        return m;
    }

    private List<Map<String, Object>> buildQ9List(Map<String, Integer> map, int totalCnt, int validCnt) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            String code = e.getKey();
            int cnt = e.getValue();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", code);
            item.put("count", cnt);
            item.put("totalRate", pct(cnt, totalCnt));
            item.put("validRate", "NA".equals(code) ? null : pct(cnt, validCnt));
            list.add(item);
        }
        return list;
    }

    private List<Map<String, Object>> toFreqList(Map<String, Integer> map, int denom, boolean flagSmallGroup) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            int cnt = e.getValue();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", e.getKey());
            item.put("count", cnt);
            item.put("rate", pct(cnt, denom));
            if (flagSmallGroup) {
                item.put("smallGroup", cnt > 0 && cnt < SMALL_GROUP_THRESHOLD && !"NO_RESP".equals(e.getKey()));
            }
            list.add(item);
        }
        return list;
    }

    private Map<String, Integer> initOrderedCountMap(String... keys) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (String k : keys) {
            map.put(k, 0);
        }
        return map;
    }

    private void inc(Map<String, Integer> map, String key) {
        Integer cur = map.get(key);
        map.put(key, cur == null ? 1 : cur + 1);
    }

    private List<String> splitLines(String text) {
        List<String> list = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) {
            return list;
        }
        String[] arr = text.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        for (String s : arr) {
            String t = s.trim();
            if (!t.isEmpty() && !list.contains(t)) {
                list.add(t);
            }
        }
        return list;
    }

    private List<String> splitPipe(String raw) {
        List<String> list = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) {
            return list;
        }
        String[] arr = raw.split("\\|");
        for (String s : arr) {
            String t = s.trim();
            if (!t.isEmpty() && !list.contains(t)) {
                list.add(t);
            }
        }
        return list;
    }

    private double avg(List<Double> values) {
        if (values == null || values.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (Double v : values) {
            sum += v;
        }
        return sum / values.size();
    }

    private double stdDev(List<Double> values) {
        if (values == null || values.size() < 2) {
            return 0.0;
        }
        double mean = avg(values);
        double sumSq = 0.0;
        for (Double v : values) {
            double diff = v - mean;
            sumSq += diff * diff;
        }
        return Math.sqrt(sumSq / values.size());
    }

    private double pct(int part, int total) {
        if (total <= 0) {
            return 0.0;
        }
        return Math.round((part * 1000.0) / total) / 10.0;
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private String str(Object obj) {
        return obj == null ? "" : String.valueOf(obj).trim();
    }

    private String defaultIfEmpty(String val, String defVal) {
        return (val == null || val.trim().isEmpty()) ? defVal : val.trim();
    }
}
