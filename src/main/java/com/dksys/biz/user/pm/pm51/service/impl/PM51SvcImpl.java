package com.dksys.biz.user.pm.pm51.service.impl;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.admin.cm.cm05.service.CM05Svc;
import com.dksys.biz.admin.cm.cm06.mapper.CM06Mapper;
import com.dksys.biz.admin.cm.cm08.service.CM08Svc;
import com.dksys.biz.user.am.am11.service.AM11Svc;
import com.dksys.biz.user.am.notification.ApprovalNotificationHistorySvc;
import com.dksys.biz.user.am.notification.Kakao10009MessageBuilder;
import com.dksys.biz.user.am.notification.Kakao10009Sender;
import com.dksys.biz.user.pm.pm30.service.PM30Svc;
import com.dksys.biz.user.pm.pm51.mapper.PM51Mapper;
import com.dksys.biz.user.pm.pm51.service.PM51Svc;
import com.dksys.biz.user.qm.qm01.mapper.QM01Mapper;
import com.dksys.biz.user.wb.wb20.service.WB20Svc;
import com.dksys.biz.user.wb.wb24.mapper.WB24Mapper;
import com.dksys.biz.util.ApprovalLineTypeGuard;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

@Service
@Transactional(rollbackFor = Exception.class)
public class PM51SvcImpl implements PM51Svc {

	private final Logger logger = LoggerFactory.getLogger(getClass());

	@Autowired
	PM51Mapper pm51Mapper;

	@Autowired
	CM08Svc cm08Svc;

	@Autowired
	QM01Mapper qm01Mapper;

	@Autowired
	WB20Svc wb20Svc;

	@Autowired
	AM11Svc am11Svc;

	@Autowired
	WB24Mapper wb24Mapper;

	@Autowired
	CM06Mapper cm06Mapper;

	@Autowired
	CM05Svc cm05Svc;

	@Autowired
	PM30Svc pm30Svc;

	@Autowired(required = false)
	Kakao10009Sender kakao10009Sender;

	@Autowired(required = false)
	Kakao10009MessageBuilder kakao10009MessageBuilder;

	@Autowired(required = false)
	ApprovalNotificationHistorySvc notificationHistory;

	@Value("${kakaoSend:false}")
	private boolean kakaoSend;

	@Override
	public int selectTripReqListCount(Map<String, String> paramMap) {
		return pm51Mapper.selectTripReqListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectTripReqList(Map<String, String> paramMap) {
		return pm51Mapper.selectTripReqList(paramMap);
	}

	@Override
	public int selectTripStatusListCount(Map<String, String> paramMap) {
		return pm51Mapper.selectTripStatusListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectTripStatusList(Map<String, String> paramMap) {
		return pm51Mapper.selectTripStatusList(paramMap);
	}

	private double parseDoubleSafe(Object obj) {
		if (obj == null) return 0.0;
		String str = String.valueOf(obj).replaceAll("[^0-9.-]", "").trim();
		if (str.isEmpty() || "-".equals(str) || ".".equals(str)) return 0.0;
		try {
			return Double.parseDouble(str);
		} catch (Exception e) {
			return 0.0;
		}
	}

	/**
	 * 출장신청서/출장복명서 일반 저장 시 공용 CM08Svc.fileUpload 호출 래퍼.
	 * - paramMap의 fileTrgtKey/pgmId를 기존 계약대로 세팅한다.
	 * - 업로드/삭제 대상 파일이 모두 비어 있으면 불필요한 공용 파일 권한 조회를 생략한다.
	 * - 파일이 있는 경우 실제 작업자(fileUserId/loginUserId), 파일트리 회사코드(fileCoCd/coCd),
	 *   첨부 대상 폴더(nodeId/comonCd)를 누락 없이 채워 공용 API(CM08Svc.fileUpload) 규격을 충족한다.
	 */
	private void uploadTripFiles(Map<String, String> paramMap, MultipartHttpServletRequest mRequest,
			String fileTrgtKey, String pgmId) throws Exception {
		paramMap.put("fileTrgtKey", fileTrgtKey);
		paramMap.put("pgmId", pgmId);

		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		Type mapListType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

		String uploadArrJson = hasText(paramMap.get("uploadFileArr")) ? paramMap.get("uploadFileArr") : "[]";
		String deleteArrJson = hasText(paramMap.get("deleteFileArr")) ? paramMap.get("deleteFileArr") : "[]";

		List<Map<String, String>> uploadFileList = gson.fromJson(uploadArrJson, mapListType);
		String[] deleteFileArr = gson.fromJson(deleteArrJson, String[].class);

		boolean hasUpload = uploadFileList != null && !uploadFileList.isEmpty();
		boolean hasDelete = deleteFileArr != null && deleteFileArr.length > 0;
		if (!hasUpload && !hasDelete) {
			return;
		}

		Map<String, String> fileParam = new HashMap<>(paramMap);
		fileParam.put("fileTrgtKey", fileTrgtKey);
		fileParam.put("pgmId", pgmId);
		fileParam.put("uploadFileArr", uploadArrJson);
		fileParam.put("deleteFileArr", deleteArrJson);

		String fileUserId = paramMap.get("fileUserId");
		if (!hasText(fileUserId)) fileUserId = paramMap.get("loginUserId");
		if (!hasText(fileUserId)) fileUserId = paramMap.get("userId");
		if (hasText(fileUserId)) {
			fileParam.put("userId", fileUserId.trim());
		}

		String fileCoCd = paramMap.get("fileCoCd");
		if (!hasText(fileCoCd) && hasUpload) {
			fileCoCd = uploadFileList.get(0).get("coCd");
		}
		if (!hasText(fileCoCd)) fileCoCd = paramMap.get("coCd");
		if (!hasText(fileCoCd)) fileCoCd = "GUN";
		fileParam.put("coCd", fileCoCd.trim());

		String comonCd = null;
		if (hasUpload) {
			comonCd = uploadFileList.get(0).get("nodeId");
		}
		if (!hasText(comonCd)) comonCd = paramMap.get("comonCd");
		if (!hasText(comonCd)) comonCd = "FILETREE";
		fileParam.put("comonCd", comonCd.trim());

		cm08Svc.fileUpload(fileParam, mRequest);
	}

	@Override
	public Map<String, Object> selectTripReqDtl(Map<String, String> paramMap) {
		String tripReqNo = paramMap.get("tripReqNo");
		if (!hasText(tripReqNo)) tripReqNo = paramMap.get("TRIP_REQ_NO");
		if (!hasText(tripReqNo)) tripReqNo = paramMap.get("reqNo");
		if (!hasText(tripReqNo)) tripReqNo = paramMap.get("todoFileTrgtKey");
		if (!hasText(tripReqNo)) tripReqNo = paramMap.get("fileTrgtKey");
		if (hasText(tripReqNo)) {
			paramMap.put("tripReqNo", tripReqNo.trim());
		} else {
			throw new IllegalArgumentException("출장신청서 번호(tripReqNo) 파라미터가 누락되었습니다.");
		}

		Map<String, Object> result = new HashMap<>();
		Map<String, String> m01 = pm51Mapper.selectTripReqM01(paramMap);
		if (m01 == null || m01.isEmpty()) {
			throw new IllegalStateException("출장신청서[" + tripReqNo + "] 마스터 정보를 찾을 수 없습니다.");
		}
		List<Map<String, String>> d01 = pm51Mapper.selectTripReqD01(paramMap);
		List<Map<String, String>> d02 = pm51Mapper.selectTripReqD02(paramMap);
		List<Map<String, String>> d03 = pm51Mapper.selectTripReqD03(paramMap);

		// TB_PM51D02에 저장된 행이 아예 없는 구 문서만 출장복명서(TB_PM52D02) 경비로 폴백한다.
		// 자금집행담당자가 의도적으로 0원 저장한 문서(d02 행 존재)는 복명서 금액으로 덮어쓰지 않는다.
		if (d02 == null || d02.isEmpty()) {
			List<Map<String, String>> rptExpense = pm51Mapper.selectTripRptExpenseSummaryByReqNo(paramMap);
			boolean hasRptData = false;
			if (rptExpense != null && !rptExpense.isEmpty()) {
				for (Map<String, String> rpt : rptExpense) {
					double krw = parseDoubleSafe(rpt.get("krwAmt"));
					if (krw > 0) {
						hasRptData = true;
						break;
					}
				}
				if (hasRptData) {
					d02 = rptExpense;
				}
			}
		}

		if (m01 != null && hasText(m01.get("tripReqNo"))) {
			try {
				Map<String, String> docIdParam = new HashMap<>();
				docIdParam.put("tripReqNo", m01.get("tripReqNo"));
				docIdParam.put("coCd", hasText(m01.get("coCd")) ? m01.get("coCd") : "GUN");
				String amDocId = pm51Mapper.selectAmDocIdByTripReqNo(docIdParam);
				if (!hasText(amDocId)) {
					syncTripReqToAm(m01);
				}
			} catch (Exception e) {
				logger.warn("출장신청서 AM 전자결재 자동 동기화 예외 (상세 조회 계속 진행): tripReqNo={}, error={}", m01.get("tripReqNo"), e.getMessage());
			}
		}

		result.put("m01", m01);
		result.put("d01", d01);
		result.put("d02", d02);
		result.put("d03", d03);
		return result;
	}

	@Override
	public int insertTripReqChg(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Map<String, String> current = pm51Mapper.selectTripReqM01(paramMap);
		if (current == null) throw new RuntimeException("출장신청서를 찾을 수 없습니다.");
		if (!"APRVSTS03".equals(current.get("aprvStsCd"))) throw new RuntimeException("결재 완료된 신청서만 변경신청할 수 있습니다.");
		paramMap.put("tripReqNo", current.get("tripReqNo"));
		if (!hasText(paramMap.get("chgReason"))) throw new RuntimeException("변경사유를 입력해주세요.");
		normalizeTripReqMasterParam(paramMap);
		validateTripReqMasterParam(paramMap);

		// 마감 검증: tripStDtm, tripEdDtm (14자리 YYYYMMDDHHMMSS)
		String tripStDtm = paramMap.get("tripStDtm");
		String tripEdDtm = paramMap.get("tripEdDtm");
		if ((tripStDtm != null && !tripStDtm.isEmpty()) || (tripEdDtm != null && !tripEdDtm.isEmpty())) {
			pm30Svc.assertNotClosed(tripStDtm, tripEdDtm);
		}

		return saveTripReqChgDetail(paramMap, mRequest);
	}

	private int saveTripReqChgDetail(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		Type listType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

		// 다음 REV_NO 계산
		int revNo = pm51Mapper.selectTripReqNextRevNo(paramMap);
		paramMap.put("revNo", String.valueOf(revNo));

		// travelers와 expenses 검증/파싱
		List<Map<String, String>> travelers = gson.fromJson(paramMap.get("travelerArr"), listType);
		validateTravelerRegistration(paramMap, travelers);
		validateTravelerDateOverlap(paramMap, travelers);
		List<Map<String, String>> expenses = gson.fromJson(paramMap.get("expenseArr"), listType);

		// 1. 현재본을 이력으로 백업 (M01/D01/D02)
		pm51Mapper.insertTripReqHistM01(paramMap);
		pm51Mapper.insertTripReqHistD01(paramMap);
		pm51Mapper.insertTripReqHistD02(paramMap);

		// 2. M01에 변경 내용 직접 적용
		pm51Mapper.updateTripReqM01(paramMap);

		// 3. D01/D02 삭제 후 새로 insert
		pm51Mapper.deleteTripReqD01(paramMap);
		if (travelers != null) {
			for (Map<String, String> row : travelers) {
				row.put("tripReqNo", paramMap.get("tripReqNo"));
				pm51Mapper.insertTripReqD01(row);
			}
		}

		pm51Mapper.deleteTripReqD02(paramMap);
		if (expenses != null) {
			for (Map<String, String> row : expenses) {
				row.put("tripReqNo", paramMap.get("tripReqNo"));
				pm51Mapper.insertTripReqD02(row);
			}
		}

		// 4. 파일 업로드
		uploadTripFiles(paramMap, mRequest, paramMap.get("tripReqNo"), "PM5101P01");

		return 1;
	}

	@Override
	public int insertTripReq(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		String tripReqNo = pm51Mapper.selectTripReqListCount(paramMap) >= 0 ? "BT" + getCurrentDateString() + "-" : null;
		normalizeTripReqMasterParam(paramMap);
		validateTripReqMasterParam(paramMap);

		// 마감 검증: tripStDtm, tripEdDtm (14자리 YYYYMMDDHHMMSS)
		String tripStDtm = paramMap.get("tripStDtm");
		String tripEdDtm = paramMap.get("tripEdDtm");
		if ((tripStDtm != null && !tripStDtm.isEmpty()) || (tripEdDtm != null && !tripEdDtm.isEmpty())) {
			pm30Svc.assertNotClosed(tripStDtm, tripEdDtm);
		}

		boolean isDraft = "Y".equals(paramMap.get("draftYn"));
		paramMap.put("aprvStsCd", isDraft ? "APRVSTS00" : "APRVSTS01");

		int result = pm51Mapper.insertTripReqM01(paramMap);

		List<Map<String, String>> travelerArr = gsonDtl.fromJson(paramMap.get("travelerArr"), dtlMap);
		validateTravelerRegistration(paramMap, travelerArr);
		validateTravelerDateOverlap(paramMap, travelerArr);
		if (travelerArr != null && !travelerArr.isEmpty()) {
			for (Map<String, String> travelerMap : travelerArr) {
				travelerMap.put("tripReqNo", paramMap.get("tripReqNo"));
				travelerMap.put("coCd", paramMap.get("coCd"));
				pm51Mapper.insertTripReqD01(travelerMap);
			}
		}

		List<Map<String, String>> expenseArr = gsonDtl.fromJson(paramMap.get("expenseArr"), dtlMap);
		if (expenseArr != null && !expenseArr.isEmpty()) {
			for (Map<String, String> expenseMap : expenseArr) {
				expenseMap.put("tripReqNo", paramMap.get("tripReqNo"));
				expenseMap.put("coCd", paramMap.get("coCd"));
				pm51Mapper.insertTripReqD02(expenseMap);
			}
		}

		List<Map<String, String>> projectArr = gsonDtl.fromJson(paramMap.get("projectArr"), dtlMap);
		if (projectArr != null && !projectArr.isEmpty()) {
			for (Map<String, String> projectMap : projectArr) {
				projectMap.put("tripReqNo", paramMap.get("tripReqNo"));
				projectMap.put("coCd", paramMap.get("coCd"));
				pm51Mapper.insertTripReqD03(projectMap);
			}
		}

		uploadTripFiles(paramMap, mRequest, paramMap.get("tripReqNo"), "PM5101P01");

		// 임시저장(draftYn=Y): 결재선 생성 및 AM 전자결재 동기화를 생략한다.
		if (isDraft) {
			return result;
		}

		if (paramMap.containsKey("approvalArr")) {
			List<Map<String, String>> approvalArr = gsonDtl.fromJson(paramMap.get("approvalArr"), dtlMap);
			approvalArr = appendTripReqApplicantApprovals(paramMap, approvalArr);
			approvalArr = reorderGeneralApprovalArr(paramMap, approvalArr);
			ApprovalLineTypeGuard.convertPostToAppr(approvalArr, paramMap.get("coCd") + "/" + paramMap.get("tripReqNo"));
			if (approvalArr != null && approvalArr.size() > 0) {
				paramMap.put("reqNo", paramMap.get("tripReqNo"));
				paramMap.put("fileTrgtKey", paramMap.get("tripReqNo"));

				String pgParam1 = "{\"actionType\":\"" + "T" + "\",";
				pgParam1 += "\"gubun\":\"" + "개인" + "\",";
				pgParam1 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
				pgParam1 += "\"tripReqNo\":\"" + paramMap.get("tripReqNo") + "\",";
				pgParam1 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

				String pgParam2 = "{\"actionType\":\"" + "S" + "\",";
				pgParam2 += "\"gubun\":\"" + "개인" + "\",";
				pgParam2 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
				pgParam2 += "\"tripReqNo\":\"" + paramMap.get("tripReqNo") + "\",";
				pgParam2 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

				int iSharng = 1;
				int iApproval = 1;
				// 자체승인(1번 결재자=작성자) 처리는 결재선 전체가 등록된 뒤로 미룬다.
				// 루프 도중에 처리하면 결재선이 1건뿐인 상태에서 결재완료 여부(MIN(SANCTN_STTUS))가 판정되어
				// 출장신청서 결재상태가 완료(APRVSTS03)로 잘못 기록된다.
				List<Map<String, String>> selfApprovalList = new ArrayList<>();
				// 타인(대리 등록자)이 신청서를 등록하는 경우에도 CREAT_ID는 등록자가 아니라 출장 신청인(reqId)을 가리켜야 한다.
				String originalReqId = resolveOriginalRequesterId(paramMap);
				for (Map<String, String> approvalMap : approvalArr) {
					approvalMap.put("reqNo", paramMap.get("reqNo"));
					approvalMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
					approvalMap.put("salesCd", approvalSalesCd(paramMap));
					fillApprovalBaseParam(approvalMap, paramMap);
					String actingUserId = approvalMap.get("userId");
					if (hasText(originalReqId)) {
						approvalMap.put("userId", originalReqId); // CREAT_ID를 출장 신청인으로 고정
					}

					if ("공유".equals(approvalMap.get("gb"))) {
						approvalMap.put("sanCtnSn", Integer.toString(iSharng));
						approvalMap.put("pgParam", pgParam1);
						insertWbsSharngListSync(approvalMap);
						iSharng++;
					} else {
						approvalMap.put("sanCtnSn", Integer.toString(iApproval));
						approvalMap.put("sanctnSn", approvalMap.get("sanCtnSn"));
						approvalMap.put("pgParam", pgParam2);
						insertWbsApprovalListSync(approvalMap);
						iApproval++;
						approvalMap.put("userId", actingUserId); // 자동승인 판정/UDT_ID는 실제 행위자 기준으로 복원
						if (approvalMap.get("userId").equals(approvalMap.get("usrNm")) && "1".equals(approvalMap.get("sanCtnSn"))) {
							approvalMap.put("todoCfOpn", "자체승인");
							approvalMap.put("todoNo", approvalMap.get("reqNo"));

							Object value = approvalMap.get("toDoKey");
							if (value != null) {
								approvalMap.put("todoKey", value.toString());
							}

							selfApprovalList.add(approvalMap);
						}
					}
				}
				for (Map<String, String> selfApprovalMap : selfApprovalList) {
					approveSelfApprovalDirectly(selfApprovalMap);
				}
			}
		}
		processTripReqApprovalArr(paramMap, gsonDtl, dtlMap, "mngApprovalArr", "관리부서");
		syncTripReqToAm(paramMap);

		return result;
	}

	@Override
	public int updateTripReq(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		paramMap.put("reqNo", paramMap.get("tripReqNo"));
		paramMap.put("fileTrgtKey", paramMap.get("tripReqNo"));

		Map<String, String> orgMap = pm51Mapper.selectTripReqM01(paramMap);
		if (orgMap == null) {
			throw new RuntimeException("출장신청서 정보를 찾을 수 없습니다.");
		}
		if (hasText(orgMap.get("payDt"))) {
			throw new RuntimeException("지급완료된 출장신청서는 수정할 수 없습니다.");
		}
		if ("Y".equals(paramMap.get("payMode"))) {
			if (pm51Mapper.selectTripRptPaidExists(paramMap) > 0) {
				throw new RuntimeException("출장복명서가 지급완료(자금처리)되어 출장신청서의 자금 내역을 수정할 수 없습니다.");
			}
		} else if (pm51Mapper.selectTripRptExists(paramMap) > 0) {
			throw new RuntimeException("출장복명서가 이미 작성되어 출장신청서의 자금 내역을 수정할 수 없습니다.");
		}

		String aprvStsCd = orgMap.get("aprvStsCd");
		boolean isDraft = "Y".equals(paramMap.get("draftYn"));
		if (isDraft && !"APRVSTS00".equals(aprvStsCd)) {
			throw new RuntimeException("이미 결재가 상신된 출장신청서는 임시저장할 수 없습니다.");
		}
		if (isDraft) {
			paramMap.put("aprvStsCd", "APRVSTS00");
		} else if ("APRVSTS00".equals(aprvStsCd)) {
			paramMap.put("aprvStsCd", "APRVSTS01");
		} else {
			paramMap.remove("aprvStsCd");
		}
		boolean salesDept = isSalesDept(paramMap.get("deptId"));
		boolean accountingDept = isAccountingDept(paramMap.get("deptId"));
		boolean payMode = "Y".equals(paramMap.get("payMode"));

		String reqUserId = orgMap.get("userId");
		String creatId = orgMap.get("creatId");
		String loginUserId = paramMap.get("userId");
		boolean isAuthor = (hasText(reqUserId) && hasText(loginUserId) && reqUserId.trim().equalsIgnoreCase(loginUserId.trim()))
		                || (hasText(creatId) && hasText(loginUserId) && creatId.trim().equalsIgnoreCase(loginUserId.trim()));

		boolean hasCompletedApproval = false;
		List<Map<String, String>> approvalChkList = pm51Mapper.selectApprovalChk(paramMap);
		if (approvalChkList != null && approvalChkList.size() > 0) {
			Map<String, String> chkMap = approvalChkList.get(0);
			String cnt = chkMap.get("cnt");
			hasCompletedApproval = cnt != null && !"0".equals(cnt);
		}

		// 본인 외 타인 결재가 진행되었거나 최종 결재완료(APRVSTS03)된 경우: 영업팀 또는 자금집행담당자(SPECRTS15)만 수정 가능
		// 등록자 본인(isAuthor)이면서 본인 결재만 진행된 상태(!hasCompletedApproval && !"APRVSTS03".equals(aprvStsCd))에서는 본문 수정 허용
		// 자금집행담당자(SPECRTS15)는 관리부서 결재 완료 여부와 무관하게 미지급 건에 대해 상단 기본정보·일정·자금 수정 가능
		boolean acctMngApprover = isAcctMngApprover(loginUserId);
		if (payMode && !acctMngApprover) {
			throw new RuntimeException("자금집행담당자(SPECRTS15)만 수정할 수 있습니다.");
		}
		if (!salesDept && !acctMngApprover) {
			if (!isAuthor || hasCompletedApproval || "APRVSTS03".equals(aprvStsCd)) {
				throw new RuntimeException("결재 진행 이후에는 영업팀 또는 자금집행담당자(SPECRTS15)만 수정할 수 있습니다.");
			}
		}
		if (salesDept && !acctMngApprover && "APRVSTS03".equals(aprvStsCd)) {
			throw new RuntimeException("결재완료 이후에는 자금집행담당자(SPECRTS15)만 수정할 수 있습니다.");
		}
//		if (accountingDept && !payMode && !"APRVSTS03".equals(aprvStsCd)) {
//			throw new RuntimeException("회계팀 경비 수정은 결재완료 이후 가능합니다.");
//		}
		if (!payMode) {
			// 마감 검증: 날짜가 바뀌는 일반 수정일 때만 (payMode=Y인 경비/지급처리 제외)
			String tripStDtm = paramMap.get("tripStDtm");
			String tripEdDtm = paramMap.get("tripEdDtm");
			if ((tripStDtm != null && !tripStDtm.isEmpty()) || (tripEdDtm != null && !tripEdDtm.isEmpty())) {
				pm30Svc.assertNotClosed(tripStDtm, tripEdDtm);
			}

			normalizeTripReqMasterParam(paramMap);
			validateTripReqMasterParam(paramMap);
		}

		boolean hasCompletedMngApproval = hasCompletedApproval(paramMap, true);

		int result = payMode ? pm51Mapper.updateTripReqPayAmounts(paramMap) : pm51Mapper.updateTripReqM01(paramMap);

		// 반려된 출장신청서 내용 수정 저장 시 결재선 초기화 및 반려 Flag clear (처음부터 재상신 가능하도록)
		if (!payMode && !isDraft) {
			Map<String, String> resetParam = new HashMap<>();
			resetParam.put("coCd", paramMap.get("coCd"));
			resetParam.put("todoNo", paramMap.get("tripReqNo"));
			resetParam.put("userId", paramMap.get("userId"));
			resetParam.put("pgmId", "PM5101P01");
			wb20Svc.resetRejectedApprovalLines(resetParam);
		}

		Map<String, String> delParam = new HashMap<>();
		delParam.put("tripReqNo", paramMap.get("tripReqNo"));
		delParam.put("reqNo", paramMap.get("tripReqNo"));
		delParam.put("salesCd", paramMap.get("salesCd"));

		if (!hasCompletedApproval && !payMode) {
			pm51Mapper.deleteTripReqApprovalLines(delParam);
		} else if (!payMode && accountingDept && !hasCompletedMngApproval) {
			pm51Mapper.deleteTripReqMngApprovalLines(delParam);
		}

		List<Map<String, String>> validatedTravelerArr = gsonDtl.fromJson(paramMap.get("travelerArr"), dtlMap);
		validateTravelerRegistration(paramMap, validatedTravelerArr);
		validateTravelerDateOverlap(paramMap, validatedTravelerArr);

		pm51Mapper.deleteTripReqD01(delParam);
		pm51Mapper.deleteTripReqD02(delParam);
		pm51Mapper.deleteTripReqD03(delParam);

		if (paramMap.get("travelerArr") != null && !paramMap.get("travelerArr").isEmpty()) {
			List<Map<String, String>> travelerArr = validatedTravelerArr;
			if (travelerArr != null && !travelerArr.isEmpty()) {
				for (Map<String, String> travelerMap : travelerArr) {
					travelerMap.put("tripReqNo", paramMap.get("tripReqNo"));
					travelerMap.put("coCd", paramMap.get("coCd"));
					pm51Mapper.insertTripReqD01(travelerMap);
				}
			}
		}

		List<Map<String, String>> expenseArr = gsonDtl.fromJson(paramMap.get("expenseArr"), dtlMap);
		if (expenseArr != null && !expenseArr.isEmpty()) {
			for (Map<String, String> expenseMap : expenseArr) {
				expenseMap.put("tripReqNo", paramMap.get("tripReqNo"));
				expenseMap.put("coCd", paramMap.get("coCd"));
				pm51Mapper.insertTripReqD02(expenseMap);
			}
		}

		List<Map<String, String>> projectArr = gsonDtl.fromJson(paramMap.get("projectArr"), dtlMap);
		if (projectArr != null && !projectArr.isEmpty()) {
			for (Map<String, String> projectMap : projectArr) {
				projectMap.put("tripReqNo", paramMap.get("tripReqNo"));
				projectMap.put("coCd", paramMap.get("coCd"));
				pm51Mapper.insertTripReqD03(projectMap);
			}
		}

		uploadTripFiles(paramMap, mRequest, paramMap.get("tripReqNo"), "PM5101P01");

		// 임시저장(draftYn=Y): 결재선 생성 및 AM 전자결재 동기화를 생략한다.
		if (isDraft) {
			return result;
		}

		if (!hasCompletedApproval && !payMode && paramMap.containsKey("approvalArr")) {
			List<Map<String, String>> approvalArr = gsonDtl.fromJson(paramMap.get("approvalArr"), dtlMap);
			approvalArr = appendTripReqApplicantApprovals(paramMap, approvalArr);
			approvalArr = reorderGeneralApprovalArr(paramMap, approvalArr);
			ApprovalLineTypeGuard.convertPostToAppr(approvalArr, paramMap.get("coCd") + "/" + paramMap.get("tripReqNo"));
			if (approvalArr != null && approvalArr.size() > 0) {
				String pgParam1 = "{\"actionType\":\"" + "T" + "\",";
				pgParam1 += "\"gubun\":\"" + "팀" + "\",";
				pgParam1 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
				pgParam1 += "\"tripReqNo\":\"" + paramMap.get("tripReqNo") + "\",";
				pgParam1 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

				String pgParam2 = "{\"actionType\":\"" + "S" + "\",";
				pgParam2 += "\"gubun\":\"" + "팀" + "\",";
				pgParam2 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
				pgParam2 += "\"tripReqNo\":\"" + paramMap.get("tripReqNo") + "\",";
				pgParam2 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

				int iSharng = 1;
				int iApproval = 1;
				// 자체승인(1번 결재자=작성자) 처리는 결재선 전체가 등록된 뒤로 미룬다.
				// 루프 도중에 처리하면 결재선이 1건뿐인 상태에서 결재완료 여부(MIN(SANCTN_STTUS))가 판정되어
				// 출장신청서 결재상태가 완료(APRVSTS03)로 잘못 기록된다.
				List<Map<String, String>> selfApprovalList = new ArrayList<>();
				// 타인(대리 등록자)이 신청서를 등록하는 경우에도 CREAT_ID는 등록자가 아니라 출장 신청인(reqId)을 가리켜야 한다.
				String originalReqId = resolveOriginalRequesterId(paramMap);
				for (Map<String, String> approvalMap : approvalArr) {
					approvalMap.put("reqNo", paramMap.get("reqNo"));
					approvalMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
					approvalMap.put("salesCd", approvalSalesCd(paramMap));
					fillApprovalBaseParam(approvalMap, paramMap);
					String actingUserId = approvalMap.get("userId");
					if (hasText(originalReqId)) {
						approvalMap.put("userId", originalReqId); // CREAT_ID를 출장 신청인으로 고정
					}

					if ("공유".equals(approvalMap.get("gb"))) {
						approvalMap.put("sanCtnSn", Integer.toString(iSharng));
						approvalMap.put("pgParam", pgParam1);
						insertWbsSharngListSync(approvalMap);
						iSharng++;
					} else {
						approvalMap.put("sanCtnSn", Integer.toString(iApproval));
						approvalMap.put("sanctnSn", approvalMap.get("sanCtnSn"));
						approvalMap.put("pgParam", pgParam2);
						insertWbsApprovalListSync(approvalMap);
						iApproval++;
						approvalMap.put("userId", actingUserId); // 자동승인 판정/UDT_ID는 실제 행위자 기준으로 복원
						if (approvalMap.get("userId").equals(approvalMap.get("usrNm")) && "1".equals(approvalMap.get("sanCtnSn"))) {
							approvalMap.put("todoCfOpn", "자체승인");
							approvalMap.put("todoNo", approvalMap.get("reqNo"));

							Object value = approvalMap.get("toDoKey");
							if (value != null) {
								approvalMap.put("todoKey", value.toString());
							}

							selfApprovalList.add(approvalMap);
						}
					}
				}
				for (Map<String, String> selfApprovalMap : selfApprovalList) {
					approveSelfApprovalDirectly(selfApprovalMap);
				}
			}
		}
		if (!payMode && (!hasCompletedApproval || (accountingDept && !hasCompletedMngApproval))) {
			processTripReqApprovalArr(paramMap, gsonDtl, dtlMap, "mngApprovalArr", "관리부서");
		}
		syncTripReqToAm(paramMap);

		return result;
	}

	/**
	 * 출장신청서/복명서 저장 중 재생성한 WB20 결재선의 자체승인을 직접 처리한다.
	 * 수정 저장 시 기존 AM 문서가 남아 있으므로 일반 승인 경로를 사용하면
	 * 이전 AM 결재 순번으로 위임되어 새 WB20 행이 미승인 상태로 남을 수 있다.
	 */
	private void approveSelfApprovalDirectly(Map<String, String> selfApprovalMap) {
		selfApprovalMap.put("amLinkedApproval", "Y");
		Map<String, String> approvalResult = wb20Svc.insertApprovalLine(selfApprovalMap);

		String resultCount = approvalResult == null ? null : approvalResult.get("RESULT_COUNT");
		if (!hasText(resultCount) && approvalResult != null) {
			resultCount = approvalResult.get("resultCount");
		}

		int updatedCount = 0;
		try {
			updatedCount = Integer.parseInt(resultCount);
		} catch (Exception ignored) {
			// 아래 공통 실패 처리에서 저장 트랜잭션을 롤백한다.
		}
		if (updatedCount <= 0) {
			throw new RuntimeException("자체승인 처리에 실패했습니다. 결재선을 확인해주세요.");
		}
	}

	private boolean isCurrentManagementApproverPending(Map<String, String> paramMap) {
		String userId = paramMap.get("userId");
		if (!hasText(userId)) return false;
		boolean authorized = false;
		for (String approverId : selectAcctMngApproverIds()) {
			if (userId.equalsIgnoreCase(approverId.trim())) {
				authorized = true;
				break;
			}
		}
		if (!authorized) return false;
		Map<String, String> query = new HashMap<>();
		query.put("todoNo", paramMap.get("tripReqNo"));
		query.put("todoDiv2CodeId", "TODODIV2191");
		List<Map<String, String>> lines = wb20Svc.selectGetApprovalList(query);
		if (lines == null) return false;
		for (Map<String, String> line : lines) {
			if (userId.equalsIgnoreCase(String.valueOf(line.get("todoId")))
					&& "N".equals(String.valueOf(line.get("sanctnSttus")))) return true;
		}
		return false;
	}

	private void processTripReqApprovalArr(Map<String, String> paramMap, Gson gsonDtl, Type dtlMap, String arrKey, String gubun) {
		if (!paramMap.containsKey(arrKey)) {
			return;
		}

		List<Map<String, String>> approvalArr = gsonDtl.fromJson(paramMap.get(arrKey), dtlMap);
		String documentNoKey = hasText(paramMap.get("tripRptNo")) ? "tripRptNo" : "tripReqNo";
		String documentNo = paramMap.get(documentNoKey);
		if (approvalArr == null || approvalArr.size() == 0) {
			return;
		}
		// 관리부서 결재는 고정 결재순번(자금담당자 -> 회계팀장 -> 부사장)을 서버에서도 항상 보장한다.
		if ("mngApprovalArr".equals(arrKey)) {
			approvalArr = reorderPayMngApprovalArr(approvalArr);
		}
		ApprovalLineTypeGuard.convertPostToAppr(approvalArr, paramMap.get("coCd") + "/" + documentNo);
		String pgParam1 = "{\"actionType\":\"" + "T" + "\",";
		pgParam1 += "\"gubun\":\"" + gubun + "\",";
		pgParam1 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
		pgParam1 += "\"" + documentNoKey + "\":\"" + documentNo + "\",";
		pgParam1 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

		String pgParam2 = "{\"actionType\":\"" + "S" + "\",";
		pgParam2 += "\"gubun\":\"" + gubun + "\",";
		pgParam2 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
		pgParam2 += "\"" + documentNoKey + "\":\"" + documentNo + "\",";
		pgParam2 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

		// 이 결재선(mngApprovalArr, 관리부서)은 최초 등록 시점뿐 아니라 지급완료처리 등 이후 시점에도
		// 행위자(paramMap.userId)에 의해 재생성될 수 있다. CREAT_ID는 항상 최초 신청자를 가리켜야 하므로
		// (자동승인 판정/UDT_ID 감사에 쓰이는 실제 행위자와는 별도로) 최초 신청자 ID를 미리 구해둔다.
		String originalReqId = resolveOriginalRequesterId(paramMap);

		int iSharng = 1;
		int iApproval = 1;
		for (Map<String, String> approvalMap : approvalArr) {
			approvalMap.put("reqNo", paramMap.get("reqNo"));
			approvalMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
			approvalMap.put("salesCd", approvalSalesCd(paramMap));
			fillApprovalBaseParam(approvalMap, paramMap);
			String actingUserId = hasText(paramMap.get("tripRptNo"))
					? tripRptWriterId(paramMap) : approvalMap.get("userId");
			if (hasText(originalReqId)) {
				approvalMap.put("userId", originalReqId); // CREAT_ID를 최초 신청자로 고정
			}

			if (isShareApproval(approvalMap)) {
				approvalMap.put("sanCtnSn", Integer.toString(iSharng));
				approvalMap.put("pgParam", pgParam1);
				insertWbsSharngListSync(approvalMap);
				iSharng++;
			} else {
				approvalMap.put("sanCtnSn", Integer.toString(iApproval));
				// 출장신청/복명서 관리부서도 기본은 결재(APPR)이나, 이미 합의(AGREE)/협조(COOP) 등이 등록되어 있으면 기존 결재구분을 유지한다.
				if ("mngApprovalArr".equals(arrKey) && !hasText(approvalMap.get("lineType"))) {
					approvalMap.put("lineType", "APPR");
				}
				approvalMap.put("pgParam", pgParam2);
				insertWbsApprovalListSync(approvalMap);
				iApproval++;
				approvalMap.put("userId", actingUserId); // 이후 자동승인 판정/UDT_ID는 실제 행위자 기준으로 복원
				if (approvalMap.get("userId").equals(approvalMap.get("usrNm"))
						&& ("1".equals(approvalMap.get("sanCtnSn")) || "2".equals(approvalMap.get("sanCtnSn")))) {
					approvalMap.put("todoCfOpn", "자동승인");
					approvalMap.put("todoNo", approvalMap.get("reqNo"));
					// wb20Mapper.updateApprovalLine의 WHERE 절이 SANCTN_SN을 필수로 매칭한다.
					// 이 값이 없으면(null) 0건 매칭되어 자동승인이 DB에 반영되지 않고 "N"(미승인) 상태로 남는다.
					approvalMap.put("sanctnSn", approvalMap.get("sanCtnSn"));

					Object value = approvalMap.get("toDoKey");
					if (value != null) {
						approvalMap.put("todoKey", value.toString());
					}

					wb20Svc.insertApprovalLine(approvalMap);
				}
			}
		}
	}

	private List<Map<String, String>> reorderPayMngApprovalArr(List<Map<String, String>> approvalArr) {
		if (approvalArr == null || approvalArr.isEmpty()) {
			return new ArrayList<>();
		}
		List<Map<String, String>> approvalRows = new ArrayList<>();
		List<Map<String, String>> shareRows = new ArrayList<>();
		for (Map<String, String> row : approvalArr) {
			if (isShareApproval(row)) {
				shareRows.add(row);
			} else {
				approvalRows.add(row);
			}
		}

		List<Map<String, String>> ordered = new ArrayList<>();
		List<Map<String, String>> remaining = new ArrayList<>(approvalRows);
		for (String fixedId : selectPayMngApproverIds()) {
			String normalizedId = fixedId == null ? "" : fixedId.trim();
			if (!hasText(normalizedId)) continue;
			Map<String, String> row = extractApprovalRowById(remaining, normalizedId);
			if (row != null) {
				ordered.add(row);
			}
		}
		ordered.addAll(remaining); // 나머지 결재선
		shareRows = filterDuplicateShareRows(ordered, shareRows);
		ordered.addAll(shareRows); // 공유선
		return ordered;
	}

	private List<Map<String, String>> reorderGeneralApprovalArr(Map<String, String> paramMap,
			List<Map<String, String>> approvalArr) {
		if (approvalArr == null || approvalArr.isEmpty()) {
			return new ArrayList<>();
		}
		List<Map<String, String>> approvalRows = new ArrayList<>();
		List<Map<String, String>> shareRows = new ArrayList<>();
		for (Map<String, String> row : approvalArr) {
			if (isShareApproval(row)) {
				shareRows.add(row);
			} else {
				approvalRows.add(row);
			}
		}

		String reqId = paramMap.get("reqId");
		if (!hasText(reqId)) reqId = paramMap.get("userId");
		if (!hasText(reqId)) reqId = paramMap.get("creatId");
		reqId = reqId == null ? "" : reqId.trim();

		String pmId = paramMap.get("pmId");
		if (!hasText(pmId) && hasText(paramMap.get("tripReqNo"))) {
			try {
				Map<String, String> qParam = new HashMap<>();
				qParam.put("tripReqNo", paramMap.get("tripReqNo"));
				Map<String, String> m01 = pm51Mapper.selectTripReqM01(qParam);
				if (m01 != null && hasText(m01.get("pmId"))) {
					pmId = m01.get("pmId");
				}
			} catch (Exception ignored) {
			}
		}
		pmId = pmId == null ? "" : pmId.trim();

		String teamMgrId = "";
		if (hasText(reqId)) {
			try {
				Map<String, String> uParam = new HashMap<>();
				uParam.put("userId", reqId);
				Map<String, String> uInfo = cm06Mapper.selectUserInfo(uParam);
				if (uInfo != null && !"TEAM01".equals(uInfo.get("teamManager")) && hasText(uInfo.get("mngId"))) {
					teamMgrId = uInfo.get("mngId").trim();
				}
			} catch (Exception ignored) {
			}
		}

		List<Map<String, String>> remaining = new ArrayList<>(approvalRows);
		List<Map<String, String>> ordered = new ArrayList<>();

		// 1순위: 기안자(신청인) -> 무조건 1번
		Map<String, String> applicantRow = extractApprovalRowById(remaining, reqId);
		// 2순위: 팀장 -> 2번
		Map<String, String> teamMgrRow = hasText(teamMgrId) ? extractApprovalRowById(remaining, teamMgrId) : null;
		// 3순위: 영업PM -> 3번
		Map<String, String> pmRow = hasText(pmId) ? extractApprovalRowById(remaining, pmId) : null;

		if (applicantRow != null) ordered.add(applicantRow);
		if (teamMgrRow != null) ordered.add(teamMgrRow);
		if (pmRow != null) ordered.add(pmRow);
		ordered.addAll(remaining); // 나머지 수동 결재선
		shareRows = filterDuplicateShareRows(ordered, shareRows);
		ordered.addAll(shareRows); // 공유선

		return ordered;
	}

	private List<Map<String, String>> reorderRptGeneralApprovalArr(Map<String, String> paramMap,
			List<Map<String, String>> approvalArr) {
		if (approvalArr == null) approvalArr = new ArrayList<>();
		List<Map<String, String>> approvalRows = new ArrayList<>();
		List<Map<String, String>> shareRows = new ArrayList<>();
		for (Map<String, String> row : approvalArr) {
			if (isShareApproval(row)) {
				shareRows.add(row);
			} else {
				approvalRows.add(row);
			}
		}

		String callerId = tripRptWriterId(paramMap);

		List<Map<String, String>> remaining = new ArrayList<>(approvalRows);
		List<Map<String, String>> ordered = new ArrayList<>();

		// 1순위: 기안자 본인 -> 무조건 1번
		Map<String, String> authorRow = extractApprovalRowById(remaining, callerId);
		if (authorRow == null && hasText(callerId)) {
			authorRow = new HashMap<>();
			authorRow.put("gb", "결재");
			authorRow.put("usrNm", callerId);
			authorRow.put("todoId", callerId);
			authorRow.put("name", hasText(paramMap.get("loginUserNm")) ? paramMap.get("loginUserNm") : callerId);
			authorRow.put("todoDiv2CodeId", "TODODIV2200");
			authorRow.put("flag", "I");
		}
		if (authorRow != null) {
			ordered.add(authorRow);
		}
		ordered.addAll(remaining);
		shareRows = filterDuplicateShareRows(ordered, shareRows);
		ordered.addAll(shareRows);
		return ordered;
	}

	// 신청인(userId)과 실제 복명서 작성자(loginUserId)를 구분한다.
	private String tripRptWriterId(Map<String, String> paramMap) {
		String writerId = paramMap.get("loginUserId");
		if (!hasText(writerId)) writerId = paramMap.get("userId");
		return writerId == null ? "" : writerId.trim();
	}

	private List<Map<String, String>> filterDuplicateShareRows(List<Map<String, String>> approvalRows,
			List<Map<String, String>> shareRows) {
		if (shareRows == null || shareRows.isEmpty()) {
			return shareRows;
		}
		Set<String> appIds = new HashSet<>();
		if (approvalRows != null) {
			for (Map<String, String> app : approvalRows) {
				String uid = getApproverId(app);
				if (uid != null && !uid.isEmpty()) {
					appIds.add(uid);
				}
			}
		}
		List<Map<String, String>> filtered = new ArrayList<>();
		for (Map<String, String> share : shareRows) {
			String uid = getApproverId(share);
			if (uid == null || !appIds.contains(uid)) {
				filtered.add(share);
			}
		}
		return filtered;
	}

	private String getApproverId(Map<String, String> row) {
		if (row == null) return null;
		String uid = row.get("usrNm");
		if (!hasText(uid)) uid = row.get("todoId");
		if (!hasText(uid)) uid = row.get("empNo");
		if (!hasText(uid)) uid = row.get("userId");
		return uid == null ? null : uid.trim();
	}

	private Map<String, String> extractApprovalRowById(List<Map<String, String>> list, String targetId) {
		if (!hasText(targetId) || list == null) return null;
		for (int i = 0; i < list.size(); i++) {
			Map<String, String> row = list.get(i);
			String rowId = hasText(row.get("usrNm")) ? row.get("usrNm") : row.get("todoId");
			if (targetId.equalsIgnoreCase(rowId == null ? "" : rowId.trim())) {
				return list.remove(i);
			}
		}
		return null;
	}

	@Override
	public int deleteTripReq(Map<String, String> paramMap) throws Exception {
		paramMap.put("reqNo", paramMap.get("tripReqNo"));

		List<Map<String, String>> approvalChkList = pm51Mapper.selectApprovalChk(paramMap);
		if (approvalChkList != null && approvalChkList.size() > 0) {
			Map<String, String> chkMap = approvalChkList.get(0);
			String cnt = chkMap.get("cnt");
			if (cnt != null && !"0".equals(cnt)) {
				throw new RuntimeException("결재처리가 이미 진행중이거나 완료된 출장신청서는 삭제할 수 없습니다.");
			}
		}

		Map<String, String> m01 = pm51Mapper.selectTripReqM01(paramMap);
		String salesCd = paramMap.get("tripReqNo");
		if (m01 != null) {
			// 마감 검증: 기존 DB의 tripStDtm, tripEdDtm
			String tripStDtm = m01.get("tripStDtm");
			String tripEdDtm = m01.get("tripEdDtm");
			if ((tripStDtm != null && !tripStDtm.isEmpty()) || (tripEdDtm != null && !tripEdDtm.isEmpty())) {
				pm30Svc.assertNotClosed(tripStDtm, tripEdDtm);
			}

			// 복명서가 작성된 경우 삭제 불가
			if ("Y".equals(m01.get("tripRptYn")) || hasText(m01.get("tripRptNo"))) {
				throw new RuntimeException("이미 복명서가 작성된 출장신청서는 삭제할 수 없습니다.");
			}

			// 결재 완료(APRVSTS03)된 경우 삭제 불가 (신청자 본인 결재만 된 진행중 APRVSTS02 상태는 위 selectApprovalChk 검증 통과 시 삭제 허용)
			String aprvStsCd = m01.get("aprvStsCd");
			if ("APRVSTS03".equals(aprvStsCd)) {
				throw new RuntimeException("결재처리가 이미 완료된 출장신청서는 삭제할 수 없습니다.");
			}

			String currentUserId = paramMap.get("userId");
			String creatId = m01.get("creatId");
			String reqId = m01.get("reqId");
			String userId = m01.get("userId");
			if (hasText(currentUserId)) {
				if (!currentUserId.equals(creatId) && !currentUserId.equals(reqId) && !currentUserId.equals(userId)) {
					throw new RuntimeException("본인이 작성하거나 신청한 출장신청서만 삭제할 수 있습니다.");
				}
			}

			String m01SalesCd = m01.get("salesCd");
			if (hasText(m01SalesCd)) {
				salesCd = m01SalesCd;
			}
		}

		Map<String, String> delParam = new HashMap<>();
		delParam.put("tripReqNo", paramMap.get("tripReqNo"));
		delParam.put("reqNo", paramMap.get("tripReqNo"));
		delParam.put("salesCd", salesCd);

		// 1. 공유선 및 결재선 CASCADE 삭제
		List<Map<String, String>> sharngChk = qm01Mapper.deleteWbsSharngListChk(delParam);
		if (sharngChk.size() > 0) {
			qm01Mapper.deleteWbsSharngList(delParam);
		}
		pm51Mapper.deleteTripReqApprovalLines(delParam);
		pm51Mapper.deleteTripReqMngApprovalLines(delParam);
		pm51Mapper.deleteAmApprovalLinesByBizKey(delParam);
		pm51Mapper.deleteAmApprovalDocByBizKey(delParam);

		// 2. 출장 디테일 및 변경이력 CASCADE 삭제
		pm51Mapper.deleteTripReqD01(delParam);
		pm51Mapper.deleteTripReqD02(delParam);
		pm51Mapper.deleteTripReqD03(delParam);
		pm51Mapper.deleteTripReqH(delParam);
		pm51Mapper.deleteTripReqH02(delParam);
		pm51Mapper.deleteTripReqH03(delParam);

		// 3. 첨부파일 CASCADE 삭제 (FILE_TRGT_TYP = 'PM5101P01')
		try {
			Map<String, String> fileSearchMap = new HashMap<>();
			fileSearchMap.put("fileTrgtTyp", "PM5101P01");
			fileSearchMap.put("fileTrgtKey", paramMap.get("tripReqNo"));
			List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(fileSearchMap);
			if (deleteFileList != null && !deleteFileList.isEmpty()) {
				for (Map<String, String> delFile : deleteFileList) {
					String fKey = delFile.get("fileKey");
					if (fKey == null || fKey.isEmpty()) fKey = delFile.get("file_key");
					if (fKey == null || fKey.isEmpty()) fKey = delFile.get("FILE_KEY");
					if (fKey != null && !fKey.isEmpty()) {
						cm08Svc.deleteFile(fKey);
					}
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		// 4. 출장신청서 마스터 삭제
		int result = pm51Mapper.deleteTripReqM01(delParam);
		return result;
	}

	private void normalizeTripReqMasterParam(Map<String, String> paramMap) {
		if (!hasText(paramMap.get("salesCd")) && hasText(paramMap.get("saledCd"))) {
			paramMap.put("salesCd", paramMap.get("saledCd"));
		}
		if (!hasText(paramMap.get("reqId")) && hasText(paramMap.get("userId"))) {
			paramMap.put("reqId", paramMap.get("userId"));
		}
	}

	private void validateTripReqMasterParam(Map<String, String> paramMap) {
		if (!hasText(paramMap.get("tripDiv"))) {
			throw new RuntimeException("출장구분을 선택해주세요.");
		}
		if (!hasText(paramMap.get("reqId"))) {
			throw new RuntimeException("신청인을 선택해주세요.");
		}
		if (isSalesInfoOptionalTripType(paramMap.get("tripTypeCds"))) {
			// Sales Code 미선택 시 출장지(고객사)는 고객사 검색으로 선택 필수
			if (!hasText(paramMap.get("salesCd")) && !hasText(paramMap.get("clntCd"))) {
				throw new RuntimeException("Sales Code가 없는 경우 출장지(고객사)를 검색하여 선택해주세요.");
			}
			return;
		}
		if (!hasText(paramMap.get("salesCd"))) {
			throw new RuntimeException("Sales Code를 선택해주세요.");
		}
		if (!hasText(paramMap.get("clntPjt"))) {
			throw new RuntimeException("프로젝트를 선택해주세요.");
		}
	}

	// 영업정보(Sales Code·영업PM·장비명·프로젝트) 선택입력 출장유형 - PM5101P01.html SALES_INFO_OPTIONAL_TRIP_TYPES 와 반드시 동기화
	private static final Set<String> SALES_INFO_OPTIONAL_TRIP_TYPES = new HashSet<>(java.util.Arrays.asList("PM51TYPE10", "PM51TYPE20", "PM51TYPE90"));

	private boolean isSalesInfoOptionalTripType(String tripTypeCds) {
		if (!hasText(tripTypeCds)) {
			return false;
		}
		return SALES_INFO_OPTIONAL_TRIP_TYPES.contains(tripTypeCds.split(",")[0].trim());
	}

	private void validateTravelerDateOverlap(Map<String, String> paramMap, List<Map<String, String>> travelerArr) {
		if ("Y".equals(paramMap.get("forceOverlap"))) {
			return;
		}
		if (travelerArr == null) return;
		for (Map<String, String> travelerMap : travelerArr) {
			String userId = travelerMap.get("userId");
			String stDtm = travelerMap.get("tripStDtm");
			String edDtm = travelerMap.get("tripEdDtm");
			if (!hasText(userId) || !hasText(stDtm) || !hasText(edDtm) || stDtm.length() < 8 || edDtm.length() < 8) {
				continue;
			}
			Map<String, String> checkParam = new HashMap<>();
			checkParam.put("userId", userId);
			checkParam.put("tripStDate", stDtm.substring(0, 8));
			checkParam.put("tripEdDate", edDtm.substring(0, 8));
			checkParam.put("tripReqNo", paramMap.get("tripReqNo"));
			List<Map<String, String>> overlapList = pm51Mapper.selectTripDateOverlapList(checkParam);
			if (overlapList != null && !overlapList.isEmpty()) {
				Map<String, String> overlap = overlapList.get(0);
				String travelerNm = hasText(travelerMap.get("userNm")) ? travelerMap.get("userNm") : userId;
				throw new RuntimeException(travelerNm + "님의 출장기간이 기등록된 " + overlap.get("docType") + "(" + overlap.get("docNo") + ")와 중복됩니다.");
			}
		}
	}

	// 출장자 등록 검증 (업무규칙 변경: 1인 1출장신청서 → 동일기간·동일장소 동행 직원을 한 신청서에 함께 등록)
	// - 직원 출장자는 신청인을 포함해 1명 이상, 같은 직원은 중복 등록 불가
	// - 외주 인력은 기존과 같이 추가 등록 가능
	private void validateTravelerRegistration(Map<String, String> paramMap, List<Map<String, String>> travelerArr) {
		if (travelerArr == null || travelerArr.isEmpty()) {
			throw new RuntimeException("출장자에 신청인이 포함되어야 합니다.");
		}

		String applicantId = paramMap.get("reqId");
		boolean hasApplicant = false;
		int employeeCount = 0;
		Set<String> employeeIds = new HashSet<>();
		for (Map<String, String> traveler : travelerArr) {
			String userId = traveler.get("userId") == null ? "" : traveler.get("userId").trim();
			boolean isOutSrc = "외주".equals(traveler.get("outSrcYn"))
					|| "Y".equalsIgnoreCase(traveler.get("outSrcYn"))
					|| "외주".equals(traveler.get("deptNm"))
					|| userId.startsWith("OUTSRC");
			if (isOutSrc) {
				continue;
			}
			employeeCount++;
			if (hasText(userId) && !employeeIds.add(userId)) {
				String travelerNm = hasText(traveler.get("userNm")) ? traveler.get("userNm") : userId;
				throw new RuntimeException(travelerNm + "님이 출장자에 중복 등록되어 있습니다.");
			}
			if (hasText(applicantId) && applicantId.equals(userId)) {
				hasApplicant = true;
			}
		}
		if (employeeCount == 0 || (hasText(applicantId) && !hasApplicant)) {
			throw new RuntimeException("출장자에 신청인이 포함되어야 합니다.");
		}
	}

	private void normalizeTripRptExpenseDate(Map<String, String> expenseDtlMap) {
		String useDt = expenseDtlMap.get("useDt");
		if (useDt != null) {
			expenseDtlMap.put("useDt", useDt.replace("-", ""));
		}
	}

	@Override
	public int updateTripReqPayDone(Map<String, String> paramMap) throws Exception {
		if (!isAccountingDept(paramMap.get("deptId")) && !isAcctMngApprover(paramMap.get("userId"))) {
			throw new RuntimeException("자금집행담당자(SPECRTS15) 또는 회계팀만 지급완료 처리할 수 있습니다.");
		}
		Map<String, String> orgMap = pm51Mapper.selectTripReqM01(paramMap);
		if (orgMap == null) {
			throw new RuntimeException("출장신청서 정보를 찾을 수 없습니다.");
		}
		if ("APRVSTS00".equals(orgMap.get("aprvStsCd"))) {
			throw new RuntimeException("임시저장 상태의 출장신청서는 지급완료 처리할 수 없습니다.");
		}
		if (hasText(orgMap.get("payDt"))) {
			throw new RuntimeException("이미 지급완료 처리된 출장신청서입니다.");
		}
		if (pm51Mapper.selectTripRptPaidExists(paramMap) > 0) {
			throw new RuntimeException("출장복명서가 지급완료(자금처리)되어 출장신청서를 지급완료 처리할 수 없습니다.");
		}
		validateTripReqGeneralApprovalDone(paramMap.get("tripReqNo"));
		return pm51Mapper.updateTripReqPayDone(paramMap);
	}

	// 지급완료 처리 전 신청부서(일반) 결재선(TODODIV2190)이 모두 승인되었는지 검증한다.
	// 안내문구는 화면(commApproval.js / PM5101P01.html) 및 WB20SvcImpl의 순차결재 안내와 동일한 형식으로 맞춘다.
	private void validateTripReqGeneralApprovalDone(String tripReqNo) {
		if (!hasText(tripReqNo)) {
			return;
		}
		Map<String, String> lineParam = new HashMap<>();
		lineParam.put("todoNo", tripReqNo);
		lineParam.put("todoDiv2CodeId", "TODODIV2190");
		List<Map<String, String>> reqLines = wb20Svc.selectGetApprovalList(lineParam);
		if (reqLines == null || reqLines.isEmpty()) {
			throw new RuntimeException("일반결재선이 등록되지 않아 지급완료 처리할 수 없습니다.");
		}

		Map<String, String> pendingLine = null;
		int pendingSn = 0;
		for (Map<String, String> line : reqLines) {
			if ("Y".equals(line.get("sanctnSttus"))) {
				continue;
			}
			int sn;
			try {
				sn = Integer.parseInt(String.valueOf(line.get("sanctnSn")));
			} catch (Exception e) {
				continue;
			}
			if (pendingLine == null || sn < pendingSn) {
				pendingLine = line;
				pendingSn = sn;
			}
		}
		if (pendingLine == null) {
			return;
		}

		String suffix = "\n일반결재가 완료되어야 지급완료 처리할 수 있습니다.";
		String name = pendingLine.get("todoNm") == null ? "" : String.valueOf(pendingLine.get("todoNm")).trim();
		String jik = pendingLine.get("jik") == null ? "" : String.valueOf(pendingLine.get("jik")).replaceAll("\\s", "");
		String nameWithJik = name + jik;
		if (nameWithJik.isEmpty()) {
			throw new RuntimeException("일반결재자가 승인하지 않은 상태입니다." + suffix);
		}
		char last = nameWithJik.charAt(nameWithJik.length() - 1);
		String particle = (last >= 0xAC00 && last <= 0xD7A3 && ((last - 0xAC00) % 28) == 0) ? "가" : "이";
		throw new RuntimeException("일반결재자 " + nameWithJik + particle + " 승인하지 않은 상태입니다." + suffix);
	}

	// 지급완료 처리 전 신청부서(일반) 결재선(TODODIV2200)이 모두 승인되었는지 검증한다 (PM5101과 동일).
	private void validateTripRptGeneralApprovalDone(String tripRptNo) {
		if (!hasText(tripRptNo)) {
			return;
		}
		Map<String, String> lineParam = new HashMap<>();
		lineParam.put("todoNo", tripRptNo);
		lineParam.put("todoDiv2CodeId", "TODODIV2200");
		List<Map<String, String>> rptLines = wb20Svc.selectGetApprovalList(lineParam);
		if (rptLines == null || rptLines.isEmpty()) {
			// 혹시 AM 연동 문서가 있으면 AM 문서 상태 확인
			Map<String, String> amDocParam = new HashMap<>();
			amDocParam.put("tripReqNo", tripRptNo);
			Map<String, String> amDoc = pm51Mapper.selectAmDocInfoByTripReqNo(amDocParam);
			if (amDoc != null && hasText(amDoc.get("docId"))) {
				String docStatus = amDoc.get("docStatus");
				if ("PROGRESS".equalsIgnoreCase(docStatus) || "APPROVED".equalsIgnoreCase(docStatus) || "COMPLETED".equalsIgnoreCase(docStatus)) {
					return;
				}
			}
			throw new RuntimeException("일반결재선이 등록되지 않아 지급완료 처리할 수 없습니다.");
		}

		Map<String, String> pendingLine = null;
		int pendingSn = 0;
		for (Map<String, String> line : rptLines) {
			if ("Y".equals(line.get("sanctnSttus")) || hasText(line.get("todoCfDt"))) {
				continue;
			}
			int sn;
			try {
				sn = Integer.parseInt(String.valueOf(line.get("sanctnSn")));
			} catch (Exception e) {
				continue;
			}
			if (pendingLine == null || sn < pendingSn) {
				pendingLine = line;
				pendingSn = sn;
			}
		}
		if (pendingLine == null) {
			return;
		}

		String suffix = "\n일반결재가 완료되어야 지급완료 처리할 수 있습니다.";
		String name = pendingLine.get("todoNm") == null ? "" : String.valueOf(pendingLine.get("todoNm")).trim();
		String jik = pendingLine.get("jik") == null ? "" : String.valueOf(pendingLine.get("jik")).replaceAll("\\s", "");
		String nameWithJik = name + jik;
		if (nameWithJik.isEmpty()) {
			throw new RuntimeException("일반결재자가 승인하지 않은 상태입니다." + suffix);
		}
		char last = nameWithJik.charAt(nameWithJik.length() - 1);
		String particle = (last >= 0xAC00 && last <= 0xD7A3 && ((last - 0xAC00) % 28) == 0) ? "가" : "이";
		throw new RuntimeException("일반결재자 " + nameWithJik + particle + " 승인하지 않은 상태입니다." + suffix);
	}

	@Override
	public int updateTripReqPayCancel(Map<String, String> paramMap) throws Exception {
		if (!isAccountingDept(paramMap.get("deptId")) && !isAcctMngApprover(paramMap.get("userId"))) {
			throw new RuntimeException("자금집행담당자(SPECRTS15) 또는 회계팀만 지급완료 취소할 수 있습니다.");
		}
		Map<String, String> orgMap = pm51Mapper.selectTripReqM01(paramMap);
		if (orgMap == null) {
			throw new RuntimeException("출장신청서 정보를 찾을 수 없습니다.");
		}
		if ("APRVSTS00".equals(orgMap.get("aprvStsCd"))) {
			throw new RuntimeException("임시저장 상태의 출장신청서는 지급완료 취소할 수 없습니다.");
		}
		if (!hasText(orgMap.get("payDt"))) {
			throw new RuntimeException("지급완료 처리된 출장신청서가 아닙니다.");
		}
		if (pm51Mapper.selectTripRptPaidExists(paramMap) > 0) {
			throw new RuntimeException("출장복명서가 지급완료(자금처리)되어 출장신청서의 지급완료를 취소할 수 없습니다.");
		}
		int result = pm51Mapper.updateTripReqPayCancel(paramMap);
		// 지급취소는 지급만 취소하고 관리부서 결재선은 유지
		// pm51Mapper.updateTripReqPayCancelMngApproval(paramMap);
		return result;
	}

	@Override
	public List<Map<String, String>> selectSignResUserlstInit(Map<String, String> paramMap) {
		return pm51Mapper.selectSignResUserlstInit(paramMap);
	}

	@Override
	public List<Map<String, String>> selectTripDateOverlapList(Map<String, String> paramMap) {
		return pm51Mapper.selectTripDateOverlapList(paramMap);
	}

	@Override
	public List<Map<String, String>> selectTripScheduleByMonth(Map<String, String> paramMap) {
		return pm51Mapper.selectTripScheduleByMonth(paramMap);
	}

	@Override
	public Map<String, String> selectSalesCodeWbsSchedule(Map<String, String> paramMap) {
		return pm51Mapper.selectSalesCodeWbsSchedule(paramMap);
	}

	@Override
	public int selectTripRptListCount(Map<String, String> paramMap) {
		return pm51Mapper.selectTripRptListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectTripRptList(Map<String, String> paramMap) {
		return pm51Mapper.selectTripRptList(paramMap);
	}

	@Override
	public List<Map<String, String>> selectTripReqForRpt(Map<String, String> paramMap) {
		return pm51Mapper.selectTripReqForRpt(paramMap);
	}

	@Override
	public Map<String, Object> selectTripRptDtl(Map<String, String> paramMap) {
		Map<String, Object> result = new HashMap<>();
		Map<String, String> m02 = pm51Mapper.selectTripRptM01(paramMap);
		List<Map<String, String>> d03 = pm51Mapper.selectTripRptD01(paramMap);
		List<Map<String, String>> d02 = pm51Mapper.selectTripRptD02(paramMap);
		String tripReqNo = (m02 != null) ? m02.get("tripReqNo") : null;
		Map<String, String> m01 = null;
		List<Map<String, String>> d01 = new ArrayList<>();
		List<Map<String, String>> reqExpItems = new ArrayList<>();
		List<Map<String, String>> reqProjectList = new ArrayList<>();
		if (hasText(tripReqNo)) {
			paramMap.put("tripReqNo", tripReqNo);
			m01 = pm51Mapper.selectTripReqM01(paramMap);
			d01 = pm51Mapper.selectTripReqD01(paramMap);
			reqExpItems = pm51Mapper.selectTripReqD02(paramMap);
			reqProjectList = pm51Mapper.selectTripReqD03(paramMap);
		} else if (m02 != null) {
			// 당일출장 단독 복명서(TRIP_REQ_NO 없음): m02 기본정보를 m01 호환 구조로 구성
			m01 = buildStandaloneReqCompatMap(m02);
		}
		List<Map<String, String>> rptProjectList = pm51Mapper.selectTripRptD03(paramMap);
		List<Map<String, String>> rptCardList = pm51Mapper.selectTripRptD04(paramMap);
		List<Map<String, String>> rptDailyList = pm51Mapper.selectTripRptD05(paramMap);
		List<Map<String, String>> rptActualList = pm51Mapper.selectTripRptD06(paramMap);

		result.put("m02", m02);
		result.put("d02", d02);
		result.put("d03", d03);
		result.put("m01", m01);
		result.put("d01", d01);
		result.put("reqExpItems", reqExpItems);
		result.put("reqProjectList", reqProjectList);
		result.put("rptProjectList", rptProjectList);
		result.put("rptCardList", rptCardList);
		result.put("rptDailyList", rptDailyList);
		result.put("rptActualList", rptActualList);

		if (m02 != null && hasText(m02.get("tripRptNo"))) {
			try {
				Map<String, String> docIdParam = new HashMap<>();
				docIdParam.put("tripReqNo", m02.get("tripRptNo"));
				docIdParam.put("coCd", hasText(m02.get("coCd")) ? m02.get("coCd") : "GUN");
				String amDocId = pm51Mapper.selectAmDocIdByTripReqNo(docIdParam);
				if (!hasText(amDocId)) {
					syncTripRptToAm(m02);
				} else {
					String refreshUserId = hasText(paramMap.get("userId")) ? paramMap.get("userId")
							: (hasText(m02.get("udtId")) ? m02.get("udtId") : m02.get("creatId"));
					refreshTripRptAmDocContent(amDocId, m02.get("tripRptNo"),
							hasText(refreshUserId) ? refreshUserId : "SYSTEM", "PM5102P01");
				}
			} catch (Exception e) {
				logger.warn("출장복명서 AM 전자결재 자동 동기화 예외 (상세 조회 계속 진행): tripRptNo={}, error={}", m02.get("tripRptNo"), e.getMessage());
			}
		}

		return result;
	}

	private Map<String, String> buildStandaloneReqCompatMap(Map<String, String> m02) {
		Map<String, String> compat = new HashMap<>();
		if (m02 == null) return compat;
		String applicantId = hasText(m02.get("userId")) ? m02.get("userId") : m02.get("creatId");
		compat.put("coCd", m02.get("coCd"));
		compat.put("tripReqNo", "");
		compat.put("dayTripYn", "Y");
		compat.put("tripDiv", hasText(m02.get("tripDiv")) ? m02.get("tripDiv") : "PM51DIV10");
		compat.put("tripDivNm", hasText(m02.get("tripDivNm")) ? m02.get("tripDivNm") : "국내");
		compat.put("tripTypeCds", m02.get("tripTypeCds"));
		compat.put("tripTypeCdsNm", m02.get("tripTypeCdsNm"));
		compat.put("tripNationNm", hasText(m02.get("tripNationNm")) ? m02.get("tripNationNm") : "");
		compat.put("tripPlace", m02.get("tripPlace"));
		compat.put("salesCd", m02.get("salesCd"));
		compat.put("clntCd", m02.get("clntCd"));
		compat.put("clntNm", m02.get("clntNm"));
		compat.put("clntPjt", m02.get("clntPjt"));
		compat.put("clntPjtNm", m02.get("clntPjtNm"));
		compat.put("equipNm", m02.get("equipNm"));
		compat.put("pmId", m02.get("pmId"));
		compat.put("pmNm", m02.get("pmNm"));
		compat.put("currCd", hasText(m02.get("currCd")) ? m02.get("currCd") : "CURR01");
		compat.put("currCdNm", hasText(m02.get("currCdNm")) ? m02.get("currCdNm") : "원화");
		compat.put("userId", applicantId);
		compat.put("reqId", applicantId);
		compat.put("userNm", m02.get("userNm"));
		compat.put("reqDt", m02.get("rptDt"));
		compat.put("tripStDtm", m02.get("actStDtm"));
		compat.put("tripEdDtm", m02.get("actEdDtm"));
		compat.put("nightCnt", "0");
		compat.put("dayCnt", "1");
		compat.put("ctrtApprovalNo", m02.get("ctrtApprovalNo"));
		compat.put("ctrtNo", m02.get("ctrtNo"));
		return compat;
	}

	private void normalizeDayTripRptParam(Map<String, String> paramMap, Gson gsonDtl, Type dtlMap) {
		paramMap.put("dayTripYn", "Y");
		paramMap.put("tripReqNo", null);
		paramMap.put("tripDiv", "PM51DIV10"); // 당일출장 국내 고정
		paramMap.put("tripNationNm", "");
		if (!hasText(paramMap.get("currCd"))) {
			paramMap.put("currCd", "CURR01");
		}
		if (!hasText(paramMap.get("reqId")) && hasText(paramMap.get("userId"))) {
			paramMap.put("reqId", paramMap.get("userId"));
		}

		// 실제 출장기간 동일 일자 검증 (0박 1일)
		String stDigits = paramMap.get("actStDtm") != null ? paramMap.get("actStDtm").replaceAll("[^0-9]", "") : "";
		String edDigits = paramMap.get("actEdDtm") != null ? paramMap.get("actEdDtm").replaceAll("[^0-9]", "") : "";
		if (stDigits.length() >= 8 && edDigits.length() >= 8 && !stDigits.substring(0, 8).equals(edDigits.substring(0, 8))) {
			throw new RuntimeException("당일출장 복명서는 출발일자와 도착일자가 동일해야 합니다. (숙박 출장은 출장신청서를 등록해 주세요.)");
		}

		// 프로젝트 1건 이상 및 당일 일자 검증 + 첫 행 기준 대표정보 백필
		List<Map<String, String>> projectList = gsonDtl.fromJson(paramMap.get("rptProjectArr"), dtlMap);
		if (projectList == null || projectList.isEmpty()) {
			throw new RuntimeException("당일출장 복명서는 프로젝트를 1건 이상 등록해야 합니다.");
		}
		String commonDay = stDigits.length() >= 8 ? stDigits.substring(0, 8) : null;
		for (Map<String, String> p : projectList) {
			String pSt = p.get("stDt") != null ? p.get("stDt").replaceAll("[^0-9]", "") : "";
			String pEd = p.get("edDt") != null ? p.get("edDt").replaceAll("[^0-9]", "") : "";
			if (pSt.length() >= 8 && pEd.length() >= 8 && !pSt.substring(0, 8).equals(pEd.substring(0, 8))) {
				throw new RuntimeException("당일출장 프로젝트의 시작일과 종료일은 동일해야 합니다.");
			}
			if (pSt.length() >= 8) {
				String d = pSt.substring(0, 8);
				if (commonDay == null) {
					commonDay = d;
				} else if (!commonDay.equals(d)) {
					throw new RuntimeException("당일출장의 모든 프로젝트와 출장자 일정은 동일한 날짜여야 합니다.");
				}
			}
			if (!hasText(p.get("tripCondCd"))) {
				throw new RuntimeException("당일출장 프로젝트의 출장조건을 선택해 주세요.");
			}
		}
		Map<String, String> firstProject = projectList.get(0);
		if (!hasText(paramMap.get("salesCd")) && hasText(firstProject.get("salesCd"))) {
			paramMap.put("salesCd", firstProject.get("salesCd"));
		}
		if (!hasText(paramMap.get("clntCd")) && hasText(firstProject.get("clntCd"))) {
			paramMap.put("clntCd", firstProject.get("clntCd"));
		}
		if (!hasText(paramMap.get("clntPjt")) && hasText(firstProject.get("clntPjt"))) {
			paramMap.put("clntPjt", firstProject.get("clntPjt"));
		}
		if (!hasText(paramMap.get("equipNm")) && hasText(firstProject.get("equipNm"))) {
			paramMap.put("equipNm", firstProject.get("equipNm"));
		}
		if (!hasText(paramMap.get("pmId")) && hasText(firstProject.get("pmId"))) {
			paramMap.put("pmId", firstProject.get("pmId"));
		}
		if (!hasText(paramMap.get("tripPlace")) && hasText(firstProject.get("clntNm"))) {
			paramMap.put("tripPlace", firstProject.get("clntNm"));
		}
	}

	@Override
	public int insertTripRpt(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		if (hasText(paramMap.get("tripReqNo"))) {
			Map<String, String> reqMap = pm51Mapper.selectTripReqM01(paramMap);
			if (reqMap != null && "APRVSTS00".equals(reqMap.get("aprvStsCd"))) {
				throw new RuntimeException("임시저장 상태의 출장신청서는 출장복명서를 작성할 수 없습니다. 먼저 출장신청서를 확정(저장+결재요청)해 주세요.");
			}
			int existCnt = pm51Mapper.selectTripRptExists(paramMap);
			if (existCnt > 0) {
				throw new RuntimeException("이미 복명서가 존재합니다");
			}
		} else {
			// 당일출장 단독 복명서 정규화 및 검증
			normalizeDayTripRptParam(paramMap, gsonDtl, dtlMap);
		}

		// 마감 검증: actStDtm, actEdDtm (14자리 YYYYMMDDHHMMSS)
		String actStDtm = paramMap.get("actStDtm");
		String actEdDtm = paramMap.get("actEdDtm");
		if ((actStDtm != null && !actStDtm.isEmpty()) || (actEdDtm != null && !actEdDtm.isEmpty())) {
			pm30Svc.assertNotClosed(actStDtm, actEdDtm);
		}

		int result = pm51Mapper.insertTripRptM01(paramMap);

		List<Map<String, String>> rptTravelerArr = gsonDtl.fromJson(paramMap.get("rptTravelerArr"), dtlMap);
		if (rptTravelerArr != null && !rptTravelerArr.isEmpty()) {
			for (Map<String, String> travelerMap : rptTravelerArr) {
				travelerMap.put("tripRptNo", paramMap.get("tripRptNo"));
				travelerMap.put("coCd", paramMap.get("coCd"));
				pm51Mapper.insertTripRptD02(travelerMap);
			}
		}

		List<Map<String, String>> rptProjectArr = gsonDtl.fromJson(paramMap.get("rptProjectArr"), dtlMap);
		if (rptProjectArr != null && !rptProjectArr.isEmpty()) {
			for (Map<String, String> projectMap : rptProjectArr) {
				projectMap.put("tripRptNo", paramMap.get("tripRptNo"));
				projectMap.put("coCd", paramMap.get("coCd"));
				pm51Mapper.insertTripRptD03(projectMap);
			}
		}

		List<Map<String, String>> rptCardArr = gsonDtl.fromJson(paramMap.get("rptCardArr"), dtlMap);
		if (rptCardArr != null && !rptCardArr.isEmpty()) {
			for (Map<String, String> cardMap : rptCardArr) {
				cardMap.put("tripRptNo", paramMap.get("tripRptNo"));
				cardMap.put("userId", paramMap.get("userId"));
				cardMap.put("pgmId", "PM5102P01");
				pm51Mapper.insertTripRptD04(cardMap);
			}
		}

		List<Map<String, String>> rptDailyArr = gsonDtl.fromJson(paramMap.get("rptDailyArr"), dtlMap);
		if (rptDailyArr != null && !rptDailyArr.isEmpty()) {
			for (Map<String, String> dailyMap : rptDailyArr) {
				dailyMap.put("tripRptNo", paramMap.get("tripRptNo"));
				dailyMap.put("creatId", paramMap.get("userId"));
				dailyMap.put("pgmId", "PM5102P01");
				pm51Mapper.insertTripRptD05(dailyMap);
			}
		}

		List<Map<String, String>> rptActualArr = gsonDtl.fromJson(paramMap.get("rptActualArr"), dtlMap);
		if (rptActualArr != null && !rptActualArr.isEmpty()) {
			for (Map<String, String> actualMap : rptActualArr) {
				actualMap.put("tripRptNo", paramMap.get("tripRptNo"));
				actualMap.put("creatId", paramMap.get("userId"));
				actualMap.put("pgmId", "PM5102P01");
				pm51Mapper.insertTripRptD06(actualMap);
			}
		}

		uploadTripFiles(paramMap, mRequest, paramMap.get("tripRptNo"), "PM5102P01");

		paramMap.put("salesCd", pm51Mapper.selectTripRptSalesCd(paramMap));

		if (!paramMap.containsKey("approvalArr")) {
			paramMap.put("approvalArr", "[]");
		}
		if (paramMap.containsKey("approvalArr")) {
			List<Map<String, String>> approvalArr = gsonDtl.fromJson(paramMap.get("approvalArr"), dtlMap);
			approvalArr = appendTripRptTravelerLeaders(paramMap, approvalArr);
			approvalArr = reorderRptGeneralApprovalArr(paramMap, approvalArr);
			ApprovalLineTypeGuard.convertPostToAppr(approvalArr, paramMap.get("coCd") + "/" + paramMap.get("tripRptNo"));
			if (approvalArr != null && approvalArr.size() > 0) {
				paramMap.put("reqNo", paramMap.get("tripRptNo"));
				paramMap.put("fileTrgtKey", paramMap.get("tripRptNo"));

				String pgParam1 = "{\"actionType\":\"" + "T" + "\",";
				pgParam1 += "\"gubun\":\"" + "개인" + "\",";
				pgParam1 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
				pgParam1 += "\"tripRptNo\":\"" + paramMap.get("tripRptNo") + "\",";
				pgParam1 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

				String pgParam2 = "{\"actionType\":\"" + "S" + "\",";
				pgParam2 += "\"gubun\":\"" + "개인" + "\",";
				pgParam2 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
				pgParam2 += "\"tripRptNo\":\"" + paramMap.get("tripRptNo") + "\",";
				pgParam2 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

				int iSharng = 1;
				int iApproval = 1;
				// 타인(대리 등록자)이 복명서를 등록/수정하는 경우에도 CREAT_ID는 등록자가 아니라 출장 신청인을 가리켜야 한다.
				String originalReqId = resolveOriginalRequesterId(paramMap);
				List<Map<String, String>> selfApprovalList = new ArrayList<>();
				for (Map<String, String> approvalMap : approvalArr) {
					approvalMap.put("reqNo", paramMap.get("reqNo"));
					approvalMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
					approvalMap.put("salesCd", approvalSalesCd(paramMap));
					fillApprovalBaseParam(approvalMap, paramMap);
					String actingUserId = tripRptWriterId(paramMap);
					if (hasText(originalReqId)) {
						approvalMap.put("userId", originalReqId); // CREAT_ID를 출장 신청인으로 고정
					}

					if ("공유".equals(approvalMap.get("gb"))) {
						approvalMap.put("sanCtnSn", Integer.toString(iSharng));
						approvalMap.put("pgParam", pgParam1);
						insertWbsSharngListSync(approvalMap);
						iSharng++;
					} else {
						approvalMap.put("sanCtnSn", Integer.toString(iApproval));
						approvalMap.put("pgParam", pgParam2);
						insertWbsApprovalListSync(approvalMap);
						iApproval++;
						approvalMap.put("userId", actingUserId); // 자동승인 판정/UDT_ID는 실제 행위자 기준으로 복원
						if ("1".equals(approvalMap.get("sanCtnSn")) && actingUserId.equals(getApproverId(approvalMap))) {
							approvalMap.put("todoCfOpn", "자체승인");
							approvalMap.put("todoNo", approvalMap.get("reqNo"));
							approvalMap.put("sanctnSn", approvalMap.get("sanCtnSn"));

							Object value = approvalMap.get("toDoKey");
							if (value != null) {
								approvalMap.put("todoKey", value.toString());
							}

							selfApprovalList.add(approvalMap);
						}
					}
				}
				for (Map<String, String> selfApprovalMap : selfApprovalList) {
					approveSelfApprovalDirectly(selfApprovalMap);
				}
			}
		}
		processTripReqApprovalArr(paramMap, gsonDtl, dtlMap, "mngApprovalArr", "관리부서");

		syncTripRptToAm(paramMap);

		return result;
	}

	@Override
	public int updateTripRpt(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		paramMap.put("reqNo", paramMap.get("tripRptNo"));
		paramMap.put("fileTrgtKey", paramMap.get("tripRptNo"));
		paramMap.put("salesCd", pm51Mapper.selectTripRptSalesCd(paramMap));

		Map<String, String> m02Param = new HashMap<>();
		m02Param.put("tripRptNo", paramMap.get("tripRptNo"));
		Map<String, String> orgRptMap = pm51Mapper.selectTripRptM01(m02Param);
		if (orgRptMap != null && "APRVSTS03".equals(orgRptMap.get("aprvStsCd"))) {
			throw new RuntimeException("결재완료된 출장복명서는 수정할 수 없습니다.");
		}

		List<Map<String, String>> approvalChkList = pm51Mapper.selectApprovalChk(paramMap);
		if (approvalChkList != null && approvalChkList.size() > 0) {
			Map<String, String> chkMap = approvalChkList.get(0);
			String cnt = chkMap.get("cnt");
			if (cnt != null && !"0".equals(cnt)) {
				throw new RuntimeException("결재가 진행중입니다");
			}
		}

		// 마감 검증: actStDtm, actEdDtm (14자리 YYYYMMDDHHMMSS)
		String actStDtm = paramMap.get("actStDtm");
		String actEdDtm = paramMap.get("actEdDtm");
		if ((actStDtm != null && !actStDtm.isEmpty()) || (actEdDtm != null && !actEdDtm.isEmpty())) {
			pm30Svc.assertNotClosed(actStDtm, actEdDtm);
		}

		if ("Y".equals(paramMap.get("dayTripYn")) || (orgRptMap != null && ("Y".equals(orgRptMap.get("dayTripYn")) || !hasText(orgRptMap.get("tripReqNo"))))) {
			normalizeDayTripRptParam(paramMap, gsonDtl, dtlMap);
		}

		int result = pm51Mapper.updateTripRptM01(paramMap);

		// 반려된 출장복명서 내용 수정 저장 시 결재선 초기화 및 반려 Flag clear (처음부터 재상신 가능하도록)
		Map<String, String> resetParam = new HashMap<>();
		resetParam.put("coCd", paramMap.get("coCd"));
		resetParam.put("todoNo", paramMap.get("tripRptNo"));
		resetParam.put("userId", paramMap.get("userId"));
		resetParam.put("pgmId", "PM5102P01");
		wb20Svc.resetRejectedApprovalLines(resetParam);

		Map<String, String> delParam = new HashMap<>();
		delParam.put("tripRptNo", paramMap.get("tripRptNo"));
		delParam.put("reqNo", paramMap.get("tripRptNo"));
		delParam.put("salesCd", approvalSalesCd(paramMap));
		if (!hasCompletedApproval(paramMap, false)) {
			pm51Mapper.deleteTripReqApprovalLines(delParam);
		}
		if (!hasCompletedApproval(paramMap, true)) {
			pm51Mapper.deleteTripReqMngApprovalLines(delParam);
		}

		List<Map<String, String>> sharngChk = qm01Mapper.deleteWbsSharngListChk(delParam);
		if (sharngChk.size() > 0) {
			qm01Mapper.deleteWbsSharngList(delParam);
		}

		pm51Mapper.deleteTripRptD02(delParam);
		pm51Mapper.deleteTripRptD03(delParam);
		// 카드사 명세는 회계 전용 경로(updateTripRptAcctSettle)로도 저장되므로, 요청에 전송된 경우에만 삭제한다
		if (paramMap.get("rptCardArr") != null) {
			pm51Mapper.deleteTripRptD04(delParam);
		}
		// 일비정산 통화별 상세는 요청에 전송된 경우에만 삭제한다
		if (paramMap.get("rptDailyArr") != null) {
			pm51Mapper.deleteTripRptD05(delParam);
		}
		// 실비정산 상세는 요청에 전송된 경우에만 삭제한다
		if (paramMap.get("rptActualArr") != null) {
			pm51Mapper.deleteTripRptD06(delParam);
		}

		List<Map<String, String>> rptTravelerArr = gsonDtl.fromJson(paramMap.get("rptTravelerArr"), dtlMap);
		if (rptTravelerArr != null && !rptTravelerArr.isEmpty()) {
			for (Map<String, String> travelerMap : rptTravelerArr) {
				travelerMap.put("tripRptNo", paramMap.get("tripRptNo"));
				travelerMap.put("coCd", paramMap.get("coCd"));
				pm51Mapper.insertTripRptD02(travelerMap);
			}
		}

		List<Map<String, String>> rptProjectArr = gsonDtl.fromJson(paramMap.get("rptProjectArr"), dtlMap);
		if (rptProjectArr != null && !rptProjectArr.isEmpty()) {
			for (Map<String, String> projectMap : rptProjectArr) {
				projectMap.put("tripRptNo", paramMap.get("tripRptNo"));
				projectMap.put("coCd", paramMap.get("coCd"));
				pm51Mapper.insertTripRptD03(projectMap);
			}
		}

		List<Map<String, String>> rptCardArr = gsonDtl.fromJson(paramMap.get("rptCardArr"), dtlMap);
		if (rptCardArr != null && !rptCardArr.isEmpty()) {
			for (Map<String, String> cardMap : rptCardArr) {
				cardMap.put("tripRptNo", paramMap.get("tripRptNo"));
				cardMap.put("userId", paramMap.get("userId"));
				cardMap.put("pgmId", "PM5102P01");
				pm51Mapper.insertTripRptD04(cardMap);
			}
		}

		List<Map<String, String>> rptDailyArr = gsonDtl.fromJson(paramMap.get("rptDailyArr"), dtlMap);
		if (rptDailyArr != null && !rptDailyArr.isEmpty()) {
			for (Map<String, String> dailyMap : rptDailyArr) {
				dailyMap.put("tripRptNo", paramMap.get("tripRptNo"));
				dailyMap.put("creatId", paramMap.get("userId"));
				dailyMap.put("pgmId", "PM5102P01");
				pm51Mapper.insertTripRptD05(dailyMap);
			}
		}

		List<Map<String, String>> rptActualArr = gsonDtl.fromJson(paramMap.get("rptActualArr"), dtlMap);
		if (rptActualArr != null && !rptActualArr.isEmpty()) {
			for (Map<String, String> actualMap : rptActualArr) {
				actualMap.put("tripRptNo", paramMap.get("tripRptNo"));
				actualMap.put("creatId", paramMap.get("userId"));
				actualMap.put("pgmId", "PM5102P01");
				pm51Mapper.insertTripRptD06(actualMap);
			}
		}

		uploadTripFiles(paramMap, mRequest, paramMap.get("tripRptNo"), "PM5102P01");

		if (!paramMap.containsKey("approvalArr")) {
			paramMap.put("approvalArr", "[]");
		}
		if (paramMap.containsKey("approvalArr")) {
			List<Map<String, String>> approvalArr = gsonDtl.fromJson(paramMap.get("approvalArr"), dtlMap);
			approvalArr = appendTripRptTravelerLeaders(paramMap, approvalArr);
			approvalArr = reorderRptGeneralApprovalArr(paramMap, approvalArr);
			ApprovalLineTypeGuard.convertPostToAppr(approvalArr, paramMap.get("coCd") + "/" + paramMap.get("tripRptNo"));
			if (approvalArr != null && approvalArr.size() > 0) {
				String pgParam1 = "{\"actionType\":\"" + "T" + "\",";
				pgParam1 += "\"gubun\":\"" + "팀" + "\",";
				pgParam1 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
				pgParam1 += "\"tripRptNo\":\"" + paramMap.get("tripRptNo") + "\",";
				pgParam1 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

				String pgParam2 = "{\"actionType\":\"" + "S" + "\",";
				pgParam2 += "\"gubun\":\"" + "팀" + "\",";
				pgParam2 += "\"coCd\":\"" + paramMap.get("coCd") + "\",";
				pgParam2 += "\"tripRptNo\":\"" + paramMap.get("tripRptNo") + "\",";
				pgParam2 += "\"userId\":\"" + paramMap.get("userId") + "\"}";

				int iSharng = 1;
				int iApproval = 1;
				// 타인(대리 등록자)이 복명서를 등록/수정하는 경우에도 CREAT_ID는 등록자가 아니라 출장 신청인을 가리켜야 한다.
				String originalReqId = resolveOriginalRequesterId(paramMap);
				List<Map<String, String>> selfApprovalList = new ArrayList<>();
				for (Map<String, String> approvalMap : approvalArr) {
					approvalMap.put("reqNo", paramMap.get("reqNo"));
					approvalMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
					approvalMap.put("salesCd", approvalSalesCd(paramMap));
					fillApprovalBaseParam(approvalMap, paramMap);
					String actingUserId = tripRptWriterId(paramMap);
					if (hasText(originalReqId)) {
						approvalMap.put("userId", originalReqId); // CREAT_ID를 출장 신청인으로 고정
					}

					if ("공유".equals(approvalMap.get("gb"))) {
						approvalMap.put("sanCtnSn", Integer.toString(iSharng));
						approvalMap.put("pgParam", pgParam1);
						insertWbsSharngListSync(approvalMap);
						iSharng++;
					} else {
						approvalMap.put("sanCtnSn", Integer.toString(iApproval));
						approvalMap.put("pgParam", pgParam2);
						insertWbsApprovalListSync(approvalMap);
						iApproval++;
						approvalMap.put("userId", actingUserId); // 자동승인 판정/UDT_ID는 실제 행위자 기준으로 복원
						if ("1".equals(approvalMap.get("sanCtnSn")) && actingUserId.equals(getApproverId(approvalMap))) {
							approvalMap.put("todoCfOpn", "자체승인");
							approvalMap.put("todoNo", approvalMap.get("reqNo"));
							approvalMap.put("sanctnSn", approvalMap.get("sanCtnSn"));

							Object value = approvalMap.get("toDoKey");
							if (value != null) {
								approvalMap.put("todoKey", value.toString());
							}

							selfApprovalList.add(approvalMap);
						}
					}
				}
				for (Map<String, String> selfApprovalMap : selfApprovalList) {
					approveSelfApprovalDirectly(selfApprovalMap);
				}
			}
		}
		processTripReqApprovalArr(paramMap, gsonDtl, dtlMap, "mngApprovalArr", "관리부서");

		syncTripRptToAm(paramMap);

		return result;
	}

	@Override
	public int updateTripRptMngEval(Map<String, String> paramMap) throws Exception {
		paramMap.put("reqNo", paramMap.get("tripRptNo"));

		Map<String, String> m02 = pm51Mapper.selectTripRptM01(paramMap);
		if (m02 == null) {
			throw new RuntimeException("출장복명서 정보를 찾을 수 없습니다.");
		}

		Map<String, String> m01 = null;
		if (hasText(m02.get("tripReqNo"))) {
			Map<String, String> reqParam = new HashMap<>();
			reqParam.put("tripReqNo", m02.get("tripReqNo"));
			m01 = pm51Mapper.selectTripReqM01(reqParam);
			if (m01 == null) {
				throw new RuntimeException("출장신청서 정보를 찾을 수 없습니다.");
			}
		}
		// 관리부서 결재까지 최종 완료된 출장복명서는 수정 불가
		if (hasCompletedApproval(paramMap, true)) {
			throw new RuntimeException("최종 결재 완료된 출장복명서는 수정할 수 없습니다.");
		}

		String applicantId = (m01 != null && hasText(m01.get("userId")))
				? m01.get("userId")
				: (hasText(m02.get("userId")) ? m02.get("userId") : m02.get("creatId"));
		String callerId = paramMap.get("userId");

		Map<String, String> userInfoParam = new HashMap<>();
		userInfoParam.put("userId", applicantId);
		Map<String, String> applicantInfo = cm06Mapper.selectUserInfo(userInfoParam);

		boolean isApplicantTeamManager = applicantInfo != null
				&& ("TEAM01".equals(applicantInfo.get("teamManager")) || "Y".equals(applicantInfo.get("teamManager")));
		boolean isSelfTeamManagerEdit = isApplicantTeamManager && hasText(applicantId) && applicantId.equals(callerId);
		boolean isProdTeamManager = applicantInfo != null
				&& hasText(applicantInfo.get("deptId"))
				&& applicantInfo.get("deptId").startsWith("GUN60")
				&& "sms".equals(callerId);
		boolean isApproverTeamManager = (applicantInfo != null
				&& hasText(applicantInfo.get("mngId"))
				&& applicantInfo.get("mngId").equals(callerId))
				|| isProdTeamManager;

		if (!isSelfTeamManagerEdit && !isApproverTeamManager) {
			throw new RuntimeException("담당 팀장만 부서장평가를 수정할 수 있습니다.");
		}

		int result = pm51Mapper.updateTripRptMngEval(paramMap);

		// AM 전자결재 연동 문서(PM52)가 존재하는 경우 최신 복명서 내용으로 본문 HTML/JSON 동기화
		String tripRptNo = paramMap.get("tripRptNo");
		Map<String, String> docParam = new HashMap<>();
		docParam.put("tripReqNo", tripRptNo);
		Map<String, String> amDoc = pm51Mapper.selectAmDocInfoByTripReqNo(docParam);
		if (amDoc != null && hasText(amDoc.get("docId"))) {
			refreshTripRptAmDocContent(amDoc.get("docId"), tripRptNo, callerId, paramMap.get("pgmId"));
		}

		// AM 결재화면(AM1201P01) 연계 전 선저장 전용 호출인 경우 결재 승인은 AM 화면에서 진행하도록 생략
		if ("Y".equals(paramMap.get("skipApproval"))) {
			return result;
		}

		// 부서장평가 저장과 동시에, 호출자 본인의 미결 결재선(TODODIV2200) 결재처리(승인완료) 진행
		// AM 전자결재 연동 문서(PM52)가 존재하는 경우 AM 승인을 우선 호출하면,
		// AM11SvcImpl.executeLinkedWb20Approval을 통해 WB20 결재선도 함께 자동 승인 연계된다.
		boolean amApproved = false;
		if (amDoc != null && hasText(amDoc.get("docId"))) {
			String docId = amDoc.get("docId");
			String amCoCd = amDoc.get("coCd");
			Map<String, Object> approvalParam = new HashMap<>();
			approvalParam.put("docId", docId);
			approvalParam.put("coCd", amCoCd);
			approvalParam.put("userId", callerId);
			String approverNm = paramMap.get("userNm");
			if (!hasText(approverNm)) {
				Map<String, String> uParam = new HashMap<>();
				uParam.put("userId", callerId);
				Map<String, String> uInfo = cm06Mapper.selectUserInfo(uParam);
				if (uInfo != null) {
					approverNm = uInfo.get("name");
				}
			}
			approvalParam.put("userNm", approverNm);
			approvalParam.put("pgmId", hasText(paramMap.get("pgmId")) ? paramMap.get("pgmId") : "PM5102P01");
			approvalParam.put("apprOpinion", hasText(paramMap.get("todoCfOpn")) ? paramMap.get("todoCfOpn") : "부서장평가 승인");
			Map<String, Object> amResult = am11Svc.approveDocument(approvalParam);
			if (amResult != null && "200".equals(String.valueOf(amResult.get("resultCode")))) {
				amApproved = true;
			} else if (amResult != null && !"200".equals(String.valueOf(amResult.get("resultCode")))) {
				throw new RuntimeException("전자결재 승인 연계 실패: " + amResult.get("resultMessage"));
			}
		}

		// AM 연계 승인이 처리되지 않은 경우(레거시 문서 또는 fallback), WB20 결재선 직접 승인 진행
		if (!amApproved) {
			Map<String, String> approvalLineParam = new HashMap<>();
			approvalLineParam.put("todoNo", tripRptNo);
			approvalLineParam.put("todoDiv2CodeId", "TODODIV2200");
			List<Map<String, String>> approvalLines = wb20Svc.selectGetApprovalList(approvalLineParam);
			if (approvalLines != null) {
				for (Map<String, String> line : approvalLines) {
					if (callerId.equals(line.get("todoId")) && !"Y".equals(line.get("sanctnSttus"))) {
						Map<String, String> approveParam = new HashMap<>(line);
						approveParam.put("todoCfOpn", hasText(paramMap.get("todoCfOpn")) ? paramMap.get("todoCfOpn") : "");
						approveParam.put("userId", callerId);
						approveParam.put("pgmId", paramMap.get("pgmId"));
						wb20Svc.insertApprovalLine(approveParam);
						break;
					}
				}
			}
		}

		return result;
	}

	@Override
	public int updateTripReqSalesInfo(Map<String, String> paramMap) throws Exception {
		Map<String, String> orgMap = pm51Mapper.selectTripReqM01(paramMap);
		if (orgMap == null) {
			throw new RuntimeException("출장신청서 정보를 찾을 수 없습니다.");
		}
		if ("APRVSTS00".equals(orgMap.get("aprvStsCd"))) {
			throw new RuntimeException("임시저장 상태의 출장신청서는 영업확인 결재할 수 없습니다.");
		}
		if (hasText(orgMap.get("payDt"))) {
			throw new RuntimeException("지급완료된 출장신청서는 수정할 수 없습니다.");
		}

		String pmId = orgMap.get("pmId");
		String callerId = paramMap.get("userId");
		if (!hasText(pmId) || !pmId.equals(callerId)) {
			throw new RuntimeException("등록된 영업PM만 이 항목을 수정할 수 있습니다.");
		}

		// 영업PM 본인의 결재선을 조회하여, 이미 결재완료(Y)했거나 결재 대상으로 등록되어 있지 않으면 거부
		// (결재완료 후에는 영업PM이라도 조회만 가능해야 함 - 임의로 재수정/재결재 불가)
		Map<String, String> approvalLineParam = new HashMap<>();
		approvalLineParam.put("todoNo", paramMap.get("tripReqNo"));
		approvalLineParam.put("todoDiv2CodeId", "TODODIV2190");
		List<Map<String, String>> approvalLines = wb20Svc.selectGetApprovalList(approvalLineParam);
		Map<String, String> myPendingLine = null;
		if (approvalLines != null) {
			for (Map<String, String> line : approvalLines) {
				if (callerId.equals(line.get("todoId"))) {
					if ("Y".equals(line.get("sanctnSttus"))) {
						throw new RuntimeException("이미 결재를 완료하여 수정할 수 없습니다.");
					}
					myPendingLine = line;
					break;
				}
			}
		}
		if (myPendingLine == null) {
			throw new RuntimeException("결재 대상으로 등록되어 있지 않아 수정할 수 없습니다.");
		}

		String tripCondCd = paramMap.get("tripCondCd");
		if (hasText(tripCondCd)) {
			for (String code : tripCondCd.split(",")) {
				if ("TRIPCOND99".equals(code.trim()) && !hasText(paramMap.get("etc"))) {
					throw new RuntimeException("출장조건 기타 내용을 입력해주세요.");
				}
			}
		}

		// 영업PM 결재 시 프로젝트 그리드(TB_PM51D03) 출장조건 필수 선택 검증 (프로젝트가 1건 이상인 경우)
		List<Map<String, String>> projectArr = null;
		Map<String, String> submittedProjectTripCond = new HashMap<>();
		if (hasText(paramMap.get("projectArr"))) {
			Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
			Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
			}.getType();
			projectArr = gsonDtl.fromJson(paramMap.get("projectArr"), dtlMap);
			if (projectArr != null) {
				for (Map<String, String> projectMap : projectArr) {
					if (projectMap == null || !hasText(projectMap.get("seq"))) {
						continue;
					}
					String seqKey = projectMap.get("seq").trim();
					String condVal = projectMap.get("tripCondCd") == null ? "" : projectMap.get("tripCondCd").trim();
					submittedProjectTripCond.put(seqKey, condVal);
				}
			}
		}
		List<Map<String, String>> dbProjects = pm51Mapper.selectTripReqD03(paramMap);
		if (dbProjects != null && !dbProjects.isEmpty()) {
			int idx = 0;
			for (Map<String, String> dbRow : dbProjects) {
				idx++;
				if (dbRow == null) continue;
				Map<?, ?> rawRow = (Map<?, ?>) dbRow;
				String seqKey = rawRow.get("seq") == null ? "" : String.valueOf(rawRow.get("seq")).trim();
				String effectiveCond = submittedProjectTripCond.containsKey(seqKey)
						? submittedProjectTripCond.get(seqKey)
						: (rawRow.get("tripCondCd") == null ? "" : String.valueOf(rawRow.get("tripCondCd")).trim());
				if (!hasText(effectiveCond)) {
					String pjtLabel = rawRow.get("clntPjtNm") != null ? String.valueOf(rawRow.get("clntPjtNm")).trim() : "";
					if (!hasText(pjtLabel) && rawRow.get("salesCd") != null) pjtLabel = String.valueOf(rawRow.get("salesCd")).trim();
					if (!hasText(pjtLabel) && rawRow.get("ordrsNo") != null) pjtLabel = String.valueOf(rawRow.get("ordrsNo")).trim();
					if (!hasText(pjtLabel)) pjtLabel = idx + "번째 프로젝트";
					throw new IllegalStateException("프로젝트(" + pjtLabel + ")의 출장조건을 선택해주세요.");
				}
			}
		}

		int result = pm51Mapper.updateTripReqSalesInfo(paramMap);

		// 영업PM 결재 시 프로젝트별 출장조건 수정 내용 저장 (TB_PM51D03.TRIP_COND_CD)
		if (projectArr != null && !projectArr.isEmpty()) {
			for (Map<String, String> projectMap : projectArr) {
				if (projectMap == null || !hasText(projectMap.get("seq"))) {
					continue;
				}
				Map<String, String> updParam = new HashMap<>();
				updParam.put("tripReqNo", paramMap.get("tripReqNo"));
				updParam.put("seq", projectMap.get("seq"));
				updParam.put("tripCondCd", projectMap.get("tripCondCd"));
				pm51Mapper.updateTripReqD03TripCond(updParam);
			}
		}

		// AM 전자결재 연동 문서(PM51)가 존재하는 경우 영업확인/출장조건/고객지원사항 변경 내용을 본문 HTML/JSON에 동기화
		Map<String, String> salesDocParam = new HashMap<>();
		salesDocParam.put("tripReqNo", paramMap.get("tripReqNo"));
		Map<String, String> salesAmDoc = pm51Mapper.selectAmDocInfoByTripReqNo(salesDocParam);
		if (salesAmDoc != null && hasText(salesAmDoc.get("docId"))) {
			refreshTripReqAmDocContent(salesAmDoc.get("docId"), paramMap.get("tripReqNo"), callerId, paramMap.get("pgmId"));
		}

		// AM 결재화면(AM1201P01) 연계 전 선저장 전용 호출인 경우 결재 승인은 AM 화면에서 진행하도록 생략
		if ("Y".equals(paramMap.get("skipApproval"))) {
			return result;
		}

		Map<String, String> approveParam = new HashMap<>(myPendingLine);
		approveParam.put("todoCfOpn", "");
		approveParam.put("userId", callerId);
		approveParam.put("pgmId", paramMap.get("pgmId"));
		wb20Svc.insertApprovalLine(approveParam);

		return result;
	}

	private void refreshTripReqAmDocContent(String docId, String tripReqNo, String userId, String pgmId) {
		if (!hasText(docId) || !hasText(tripReqNo)) {
			return;
		}
		Map<String, String> qMap = new HashMap<>();
		qMap.put("tripReqNo", tripReqNo);
		Map<String, String> latestM01 = pm51Mapper.selectTripReqM01(qMap);
		if (latestM01 == null) {
			return;
		}
		Map<String, String> renderMap = new HashMap<>();
		for (Map.Entry<?, ?> entry : ((Map<?, ?>) latestM01).entrySet()) {
			if (entry.getKey() != null && entry.getValue() != null) {
				renderMap.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
			}
		}
		Map<String, Object> amParam = new HashMap<>();
		amParam.put("docId", docId);
		amParam.put("docTitle", buildTripReqApprovalTitle(renderMap));
		amParam.put("docDataJson", new GsonBuilder().disableHtmlEscaping().create().toJson(renderMap));
		amParam.put("docRenderHtml", buildTripReqApprovalHtml(renderMap));
		amParam.put("userId", userId);
		amParam.put("pgmId", hasText(pgmId) ? pgmId : "PM5101P01");
		am11Svc.updateApprovalDocContent(amParam);
	}

	private void refreshTripRptAmDocContent(String docId, String tripRptNo, String userId, String pgmId) {
		if (!hasText(docId) || !hasText(tripRptNo)) {
			return;
		}
		Map<String, String> rptParam = new HashMap<>();
		rptParam.put("tripRptNo", tripRptNo);
		Map<String, String> renderMap = enrichTripRptAmMap(rptParam);
		if (renderMap.isEmpty()) {
			return;
		}
		Map<String, Object> amParam = new HashMap<>();
		amParam.put("docId", docId);
		amParam.put("docTitle", buildTripRptApprovalTitle(renderMap));
		amParam.put("docDataJson", new GsonBuilder().disableHtmlEscaping().create().toJson(renderMap));
		amParam.put("docRenderHtml", buildTripRptApprovalHtml(renderMap));
		amParam.put("userId", userId);
		amParam.put("pgmId", hasText(pgmId) ? pgmId : "PM5102P01");
		am11Svc.updateApprovalDocContent(amParam);
	}

	@Override
	public int deleteTripRpt(Map<String, String> paramMap) throws Exception {
		paramMap.put("reqNo", paramMap.get("tripRptNo"));

		// 마감 검증: 기존 DB의 actStDtm, actEdDtm
		Map<String, String> m01 = pm51Mapper.selectTripRptM01(paramMap);
		if (m01 != null) {
			String actStDtm = m01.get("actStDtm");
			String actEdDtm = m01.get("actEdDtm");
			if ((actStDtm != null && !actStDtm.isEmpty()) || (actEdDtm != null && !actEdDtm.isEmpty())) {
				pm30Svc.assertNotClosed(actStDtm, actEdDtm);
			}
		}

		List<Map<String, String>> approvalChkList = pm51Mapper.selectApprovalChk(paramMap);
		if (approvalChkList != null && approvalChkList.size() > 0) {
			Map<String, String> chkMap = approvalChkList.get(0);
			String cnt = chkMap.get("cnt");
			if (cnt != null && !"0".equals(cnt)) {
				throw new RuntimeException("결재처리가 이미 진행중이거나 완료된 복명서는 삭제할 수 없습니다.");
			}
		}

		Map<String, String> delParam = new HashMap<>();
		delParam.put("tripRptNo", paramMap.get("tripRptNo"));
		delParam.put("reqNo", paramMap.get("tripRptNo"));
		String rptDelSalesCd = pm51Mapper.selectTripRptSalesCd(paramMap);
		delParam.put("salesCd", hasText(rptDelSalesCd) ? rptDelSalesCd : paramMap.get("tripRptNo"));

		pm51Mapper.deleteTripReqApprovalLines(delParam);
		pm51Mapper.deleteTripReqMngApprovalLines(delParam);

		// AM11 전자결재 문서/결재선 삭제는 ERP_BIZ_KEY(=TRIP_RPT_NO) 유니크 키만으로 특정한다 (CO_CD 조건 불필요).
		Map<String, String> amDelParam = new HashMap<>();
		amDelParam.put("tripReqNo", paramMap.get("tripRptNo"));
		pm51Mapper.deleteAmApprovalLinesByBizKey(amDelParam);
		pm51Mapper.deleteAmApprovalDocByBizKey(amDelParam);

		// 공유선(WBS) CASCADE 삭제 - deleteTripReq/updateTripRpt 와 동일한 관례
		// (기존에 여기 누락되어 복명서에 등록된 공유자가 삭제 후에도 TB_WB20M03 에 고아로 남는 문제가 있었음)
		List<Map<String, String>> sharngChk = qm01Mapper.deleteWbsSharngListChk(delParam);
		if (sharngChk.size() > 0) {
			qm01Mapper.deleteWbsSharngList(delParam);
		}

		pm51Mapper.deleteTripRptD02(delParam);
		pm51Mapper.deleteTripRptD03(delParam);
		pm51Mapper.deleteTripRptD04(delParam);
		pm51Mapper.deleteTripRptD05(delParam);
		pm51Mapper.deleteTripRptD06(delParam);
		pm51Mapper.deleteTripRptD01(delParam);

		// 첨부파일 CASCADE 삭제 (FILE_TRGT_TYP = 'PM5102P01')
		try {
			Map<String, String> fileSearchMap = new HashMap<>();
			fileSearchMap.put("fileTrgtTyp", "PM5102P01");
			fileSearchMap.put("fileTrgtKey", paramMap.get("tripRptNo"));
			List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(fileSearchMap);
			if (deleteFileList != null && !deleteFileList.isEmpty()) {
				for (Map<String, String> delFile : deleteFileList) {
					String fKey = delFile.get("fileKey");
					if (fKey == null || fKey.isEmpty()) fKey = delFile.get("file_key");
					if (fKey == null || fKey.isEmpty()) fKey = delFile.get("FILE_KEY");
					if (fKey != null && !fKey.isEmpty()) {
						cm08Svc.deleteFile(fKey);
					}
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}

		int result = pm51Mapper.deleteTripRptM01(delParam);
		return result;
	}

	private String getCurrentDateString() {
		return new java.text.SimpleDateFormat("yyyyMMdd").format(new java.util.Date());
	}

	//영업팀코드 앞자리 (TRN30, GUN30)
	private boolean isSalesDept(String deptId) {
		return deptId != null && (deptId.startsWith("GUN30") || deptId.startsWith("TRN30"));
	}

	//회계팀코드 앞자리 (GUN20, GUN80)
	private boolean isAccountingDept(String deptId) {
		return deptId != null && (deptId.startsWith("GUN20") || deptId.startsWith("GUN80"));
	}

	//공통 Util
	private boolean hasText(String value) {
		return value != null && value.trim().length() > 0;
	}

	// 결재행(TB_WB20M03)에 저장할 Sales Code.
	// 화면 전달값 → 마스터 보완 조회 → 문서번호(tripRptNo/tripReqNo) 순으로 채운다(PM07 reqNo 선례와 동일).
	// SALES_CD가 NULL이면 결재함의 '이전 미결자 존재여부' 판정 조인(S.SALES_CD = T.SALES_CD)이
	// NULL 비교로 항상 어긋나서, 순차결재 대상인데도 이전 미결이 없는 것으로 취급된다.
	private String approvalSalesCd(Map<String, String> paramMap) {
		String salesCd = paramMap.get("salesCd");
		if (hasText(salesCd)) {
			return salesCd;
		}
		try {
			if (hasText(paramMap.get("tripRptNo"))) {			// 출장복명서: 연결된 출장신청서의 Sales Code
				Map<String, String> rptParam = new HashMap<>();
				rptParam.put("tripRptNo", paramMap.get("tripRptNo"));
				salesCd = pm51Mapper.selectTripRptSalesCd(rptParam);
			} else if (hasText(paramMap.get("tripReqNo"))) {	// 출장신청서
				Map<String, String> reqParam = new HashMap<>();
				reqParam.put("tripReqNo", paramMap.get("tripReqNo"));
				Map<String, String> m01 = pm51Mapper.selectTripReqM01(reqParam);
				if (m01 != null && m01.get("salesCd") != null) {
					salesCd = String.valueOf(m01.get("salesCd"));
				}
			}
		} catch (Exception e) {
			// 보완 조회 실패 시 아래 문서번호 대체로 진행한다.
		}
		if (!hasText(salesCd)) {
			salesCd = hasText(paramMap.get("tripRptNo")) ? paramMap.get("tripRptNo") : paramMap.get("tripReqNo");
		}
		return salesCd;
	}

	//출장비 결재확인
	private boolean hasCompletedApproval(Map<String, String> paramMap, boolean managementOnly) {
		List<Map<String, String>> approvalChkList = managementOnly
				? pm51Mapper.selectApprovalMngChk(paramMap)
				: pm51Mapper.selectApprovalChk(paramMap);
		if (approvalChkList == null || approvalChkList.size() == 0) {
			return false;
		}
		String cnt = approvalChkList.get(0).get("cnt");
		return cnt != null && !"0".equals(cnt);
	}

	private List<Map<String, String>> appendTripRptTravelerLeaders(Map<String, String> paramMap,
			List<Map<String, String>> approvalArr) {
		List<Map<String, String>> sourceArr = approvalArr == null ? new ArrayList<>() : approvalArr;

		// [예외] sms가 GUN60(생산팀) 소속 팀원을 대신해 입력하는 경우, 출장자 본인결재는 자동추가하지 않음
		String callerId = tripRptWriterId(paramMap);
		String skipSelfApprovalUserId = null;
		if ("sms".equals(callerId)) {
			Map<String, String> reqParam = new HashMap<>();
			reqParam.put("tripReqNo", paramMap.get("tripReqNo"));
			Map<String, String> reqM01 = pm51Mapper.selectTripReqM01(reqParam);
			String applicantId = reqM01 != null ? reqM01.get("userId") : null;
			if (hasText(applicantId) && !applicantId.equals(callerId)) {
				Map<String, String> reqUserInfoParam = new HashMap<>();
				reqUserInfoParam.put("userId", applicantId);
				Map<String, String> reqUserInfo = cm06Mapper.selectUserInfo(reqUserInfoParam);
				String reqDeptId = reqUserInfo != null ? reqUserInfo.get("deptId") : null;
				if (hasText(reqDeptId) && reqDeptId.startsWith("GUN60")) {
					skipSelfApprovalUserId = applicantId;
				}
			}
		}

		// 화면에서 온 결재선 자체의 중복 아이디 제거 (결재/공유 각각 첫 행만 유지)
		List<Map<String, String>> mergedApprovalArr = new ArrayList<>();
		Set<String> registeredUserIds = new HashSet<>();
		Set<String> sharedUserIds = new HashSet<>();
		for (Map<String, String> approvalMap : sourceArr) {
			String userId = approvalMap.get("usrNm");
			if (!hasText(userId)) {
				userId = approvalMap.get("todoId");
			}
			String userIdKey = hasText(userId) ? userId.trim().toLowerCase(java.util.Locale.ROOT) : "";
			if (!isShareApproval(approvalMap) && hasText(skipSelfApprovalUserId)
					&& userIdKey.equals(skipSelfApprovalUserId.trim().toLowerCase(java.util.Locale.ROOT))) continue;
			Set<String> idSet = "공유".equals(approvalMap.get("gb")) ? sharedUserIds : registeredUserIds;
			if (hasText(userIdKey) && !idSet.add(userIdKey)) {
				continue;
			}
			mergedApprovalArr.add(approvalMap);
		}

		List<Map<String, String>> leaderArr = pm51Mapper.selectTripRptTravelerApprovalLines(paramMap);
		if (leaderArr == null || leaderArr.isEmpty()) {
			return mergedApprovalArr;
		}

		for (Map<String, String> leaderRow : leaderArr) {
			String userId = leaderRow.get("usrNm");
			String userIdKey = hasText(userId) ? userId.trim().toLowerCase(java.util.Locale.ROOT) : "";
			if (!hasText(userIdKey)
					|| (hasText(skipSelfApprovalUserId) && userIdKey.equals(skipSelfApprovalUserId.trim().toLowerCase(java.util.Locale.ROOT)))
					|| !registeredUserIds.add(userIdKey)) {
				continue;
			}
			// 조회 결과(CamelMap)는 put 시 키가 변형되므로 일반 HashMap으로 복사해서 사용
			Map<String, String> leaderMap = new HashMap<>(leaderRow);
			leaderMap.put("gb", "결재");
			leaderMap.put("todoDiv2CodeId", "TODODIV2200");
			leaderMap.put("flag", "I");
			leaderMap.put("coCd", paramMap.get("coCd"));
			mergedApprovalArr.add(leaderMap);
		}
		return mergedApprovalArr;
	}

	private List<Map<String, String>> appendTripReqApplicantApprovals(Map<String, String> paramMap,
			List<Map<String, String>> approvalArr) {
		List<Map<String, String>> mergedApprovalArr = approvalArr == null ? new ArrayList<>() : approvalArr;
		Set<String> registeredUserIds = new HashSet<>();
		for (Map<String, String> approvalMap : mergedApprovalArr) {
			String userId = hasText(approvalMap.get("usrNm")) ? approvalMap.get("usrNm") : approvalMap.get("todoId");
			if (hasText(userId)) {
				registeredUserIds.add(userId.trim().toLowerCase(java.util.Locale.ROOT));
			}
		}

		String reqId = paramMap.get("reqId");
		if (!hasText(reqId)) {
			return mergedApprovalArr;
		}

		// [예외] sms가 GUN60(생산팀) 소속 팀원을 대신해 입력하는 경우, 출장자 본인결재는 자동추가하지 않음
		String callerId = paramMap.get("userId");
		if ("sms".equals(callerId) && !reqId.equals(callerId)) {
			Map<String, String> reqUserInfoParam = new HashMap<>();
			reqUserInfoParam.put("userId", reqId);
			Map<String, String> reqUserInfo = cm06Mapper.selectUserInfo(reqUserInfoParam);
			String reqDeptId = reqUserInfo != null ? reqUserInfo.get("deptId") : null;
			if (hasText(reqDeptId) && reqDeptId.startsWith("GUN60")) {
				return mergedApprovalArr;
			}
		}

		if (registeredUserIds.add(reqId.trim().toLowerCase(java.util.Locale.ROOT))) {
			Map<String, String> applicantMap = new HashMap<>();
			applicantMap.put("gb", "결재");
			applicantMap.put("usrNm", reqId);
			applicantMap.put("todoId", reqId);
			applicantMap.put("name", hasText(paramMap.get("reqNm")) ? paramMap.get("reqNm") : reqId);
			applicantMap.put("todoDiv2CodeId", "TODODIV2190");
			applicantMap.put("flag", "I");
			mergedApprovalArr.add(applicantMap);
		}


		return mergedApprovalArr;
	}

	private List<Map<String, String>> appendPayMngApprovals(Map<String, String> paramMap,
			List<Map<String, String>> approvalArr) {
		List<Map<String, String>> mergedApprovalArr = approvalArr == null ? new ArrayList<>() : approvalArr;
		Set<String> registeredUserIds = new HashSet<>();
		for (Map<String, String> approvalMap : mergedApprovalArr) {
			String userId = hasText(approvalMap.get("usrNm")) ? approvalMap.get("usrNm") : approvalMap.get("todoId");
			if (hasText(userId)) {
				registeredUserIds.add(userId.trim().toLowerCase(java.util.Locale.ROOT));
			}
		}
		for (String rawUserId : selectPayMngApproverIds()) {
			String userId = rawUserId == null ? "" : rawUserId.trim();
			if (!hasText(userId)) continue;
			if (registeredUserIds.add(userId.toLowerCase(java.util.Locale.ROOT))) {
				Map<String, String> approvalMap = new HashMap<>();
				approvalMap.put("gb", "결재");
				approvalMap.put("usrNm", userId);
				approvalMap.put("todoId", userId);
				approvalMap.put("name", userId);
				approvalMap.put("todoDiv2CodeId", "TODODIV2191");
				approvalMap.put("flag", "I");
				mergedApprovalArr.add(approvalMap);
			}
		}
		return mergedApprovalArr;
	}

	// 관리부서 결재자 고정 ID 목록 (공통코드 CODE_ID='SPECRTS14'의 CODE_ETC, 콤마 구분)
	private String[] selectPayMngApproverIds() {
		Map<String, String> codeMap = new HashMap<>();
		codeMap.put("codeId", "SPECRTS14");
		Map<String, String> codeDetail = cm05Svc.selectCodeInfo(codeMap);
		if (codeDetail == null) {
			return new String[0];
		}
		String codeEtc = codeDetail.get("codeEtc");
		if (!hasText(codeEtc) || "null".equals(codeEtc)) {
			return new String[0];
		}
		return codeEtc.split(",");
	}

	// 회계담당자 고정 ID 목록 (공통코드 CODE_ID='SPECRTS15'의 CODE_ETC, 콤마 구분)
	private String[] selectAcctMngApproverIds() {
		Map<String, String> codeMap = new HashMap<>();
		codeMap.put("codeId", "SPECRTS15");
		Map<String, String> codeDetail = cm05Svc.selectCodeInfo(codeMap);
		if (codeDetail == null) {
			return new String[0];
		}
		String codeEtc = codeDetail.get("codeEtc");
		if (!hasText(codeEtc) || "null".equals(codeEtc)) {
			return new String[0];
		}
		return codeEtc.split(",");
	}

	// 로그인 사용자가 자금담당자(SPECRTS15) 권한자인지. 회계팀 부서(deptId GUN20/GUN80)와 별개로
	// SPECRTS15 코드 등록자는 지급완료 전 출장기간 등 내용 수정 권한을 가진다.
	private boolean isAcctMngApprover(String loginUserId) {
		if (!hasText(loginUserId)) return false;
		for (String approverId : selectAcctMngApproverIds()) {
			if (approverId != null && loginUserId.trim().equalsIgnoreCase(approverId.trim())) {
				return true;
			}
		}
		return false;
	}

	// WB20(TB_WB20M03) MAX(TODO_KEY)+1 동시성 직렬화는 트랜잭션 경계 밖(PM51Ctr)에서 보장한다.
	// 트랜잭션 내부 synchronized는 커밋 전 락 해제로 인해 동일 TODO_KEY 채번 및 Java-DB 교착(Deadlock)을 유발한다.
	private void insertWbsApprovalListSync(Map<String, String> approvalMap) {
		fillApprovalBaseParam(approvalMap, null);
		qm01Mapper.insertWbsApprovalList(approvalMap);
	}

	private void insertWbsSharngListSync(Map<String, String> approvalMap) {
		fillApprovalBaseParam(approvalMap, null);
		qm01Mapper.insertWbsSharngList(approvalMap);
	}

	// 관리부서결재선(mngApprovalArr) 행 생성 시 CREAT_ID로 쓸 "최초 신청자" ID를 구한다.
	// 우선순위: 1) 프론트가 보낸 reqId(PM5101 지급처리 흐름에서 전송) 2) DB 조회 폴백
	// (PM5102 복명서 흐름은 reqId를 보내지 않으므로, tripRptNo -> TRIP_REQ_NO -> TB_PM51M01.USER_ID로 역추적한다).
	private String resolveOriginalRequesterId(Map<String, String> paramMap) {
		String reqId = paramMap.get("reqId");
		if (hasText(reqId)) {
			return reqId.trim();
		}
		try {
			if (hasText(paramMap.get("tripReqNo"))) {
				Map<String, String> reqParam = new HashMap<>();
				reqParam.put("tripReqNo", paramMap.get("tripReqNo"));
				Map<String, String> reqM01 = pm51Mapper.selectTripReqM01(reqParam);
				if (reqM01 != null && hasText(reqM01.get("userId"))) {
					return reqM01.get("userId").trim();
				}
			} else if (hasText(paramMap.get("tripRptNo"))) {
				Map<String, String> rptParam = new HashMap<>();
				rptParam.put("tripRptNo", paramMap.get("tripRptNo"));
				Map<String, String> rptM01 = pm51Mapper.selectTripRptM01(rptParam);
				if (rptM01 != null) {
					if (hasText(rptM01.get("tripReqNo"))) {
						Map<String, String> reqParam = new HashMap<>();
						reqParam.put("tripReqNo", rptM01.get("tripReqNo"));
						Map<String, String> reqM01 = pm51Mapper.selectTripReqM01(reqParam);
						if (reqM01 != null && hasText(reqM01.get("userId"))) {
							return reqM01.get("userId").trim();
						}
					}
					if (hasText(rptM01.get("userId"))) {
						return rptM01.get("userId").trim();
					}
					if (hasText(rptM01.get("creatId"))) {
						return rptM01.get("creatId").trim();
					}
				}
			}
		} catch (Exception ignored) {
			// 조회 실패 시 폴백 없이 null 반환 -> 호출부에서 paramMap.userId(행위자)를 그대로 사용
		}
		return null;
	}

	private void fillApprovalBaseParam(Map<String, String> approvalMap, Map<String, String> paramMap) {
		if (paramMap != null) {
			if (!hasText(paramMap.get("coCd"))) {
				throw new IllegalArgumentException("PM51 WB20 필수값(coCd)이 누락되었습니다.");
			}
			String pgmId = paramMap.get("pgmId");
			approvalMap.put("pgmId", pgmId);
			approvalMap.put("pgPath", approvalPgPath(pgmId));
			approvalMap.put("userId", paramMap.get("userId"));
			// TB_WB20M03.CO_CD는 필수키이므로 WB20 생성 호출에 반드시 전달한다.
			approvalMap.put("coCd", paramMap.get("coCd"));
			approvalMap.put("todoDiv1CodeId", isShareApproval(approvalMap) ? "TODODIV10" : "TODODIV20");
			approvalMap.put("todoCoCd", paramMap.get("coCd"));
			approvalMap.put("histNo", "");
			approvalMap.put("sanctnSttus", "N");
			if (!hasText(approvalMap.get("todoTitle"))) {
				// WB20 TODO_TITL을 AM DOC_TITLE과 동일 형식으로 통일(신청자·출장지 포함, 신청/보고 분기)
				approvalMap.put("todoTitle", hasText(paramMap.get("tripRptNo"))
						? buildTripRptApprovalTitle(paramMap)
						: buildTripReqApprovalTitle(paramMap));
			}
			if (!hasText(approvalMap.get("todoTitl"))) {
				approvalMap.put("todoTitl", approvalMap.get("todoTitle"));
			}
		}
		// 신규 결재선 INSERT 시 기존 todoKey/toDoKey/TODO_KEY 속성을 제거하여 MyBatis selectKey가 유니크한 TODO_KEY를 항상 새로 생성하도록 함
		approvalMap.remove("todoKey");
		approvalMap.remove("toDoKey");
		approvalMap.remove("TODO_KEY");
	}

	private String approvalPgPath(String pgmId) {
		if ("PM5102P01".equals(pgmId)) {
			return "/user/pm/pm51/PM5102P01.html";
		}
		return "/user/pm/pm51/PM5101P01.html";
	}

	private String approvalTitle(Map<String, String> paramMap) {
		if (hasText(paramMap.get("approvalTitle"))) {
			return paramMap.get("approvalTitle");
		}
		if (hasText(paramMap.get("tripRptNo"))) {
			return paramMap.get("tripRptNo") + " 출장보고서";
		}
		return paramMap.get("tripReqNo") + " 출장신청서";
	}

	private boolean isShareApproval(Map<String, String> approvalMap) {
		String todoDiv2CodeId = approvalMap.get("todoDiv2CodeId");
		return "TODODIV1190".equals(todoDiv2CodeId)
				|| "TODODIV1191".equals(todoDiv2CodeId)
				|| "TODODIV1200".equals(todoDiv2CodeId)
				|| "TODODIV1201".equals(todoDiv2CodeId)
				|| "공유".equals(approvalMap.get("gb"));
	}

	// 결재/공유 그룹 우선순위: 일반결재(2190/2200) -> 관리부서결재(2191/2201)
	private int getApprovalGroupPriority(String todoDiv2CodeId) {
		if ("TODODIV2190".equals(todoDiv2CodeId) || "TODODIV2200".equals(todoDiv2CodeId)
				|| "TODODIV1190".equals(todoDiv2CodeId) || "TODODIV1200".equals(todoDiv2CodeId)) {
			return 1; // 1단계: 일반 결재선 및 일반 공유선 (1, 2, 3...)
		}
		if ("TODODIV2191".equals(todoDiv2CodeId) || "TODODIV2201".equals(todoDiv2CodeId)
				|| "TODODIV1191".equals(todoDiv2CodeId) || "TODODIV1201".equals(todoDiv2CodeId)) {
			return 2; // 2단계: 관리부서 결재선 및 관리부서 공유선 (1, 2, 3...)
		}
		return 9;
	}

	private void syncTripReqToAm(Map<String, String> paramMap) {
		try {
			String tripReqNo = paramMap.get("tripReqNo");
			if (!hasText(tripReqNo)) {
				tripReqNo = paramMap.get("reqNo");
			}
			if (!hasText(tripReqNo)) {
				return;
			}

			String coCd = hasText(paramMap.get("coCd")) ? paramMap.get("coCd") : "GUN";

			// reqDt/creatDttm 뿐 아니라 tripPlace가 없을 때도 M01 백필(제목의 '(출장지)' 누락 방지)
			if (!hasText(paramMap.get("reqDt")) || !hasText(paramMap.get("creatDttm")) || !hasText(paramMap.get("tripPlace"))) {
				Map<String, String> qMap = new HashMap<>();
				qMap.put("tripReqNo", tripReqNo);
				Map<String, String> dbM01 = pm51Mapper.selectTripReqM01(qMap);
				if (dbM01 != null) {
					for (Map.Entry<String, String> entry : dbM01.entrySet()) {
						if (!hasText(paramMap.get(entry.getKey())) && entry.getValue() != null) {
							paramMap.put(entry.getKey(), String.valueOf(entry.getValue()));
						}
					}
				}
			}

			Map<String, String> wb20Query = new HashMap<>();
			wb20Query.put("todoNo", tripReqNo);
			wb20Query.put("coCd", coCd);
			List<Map<String, String>> wb20Lines = wb20Svc.selectGetApprovalList(wb20Query);
			if (wb20Lines == null || wb20Lines.isEmpty()) {
				return;
			}

			// 결재선(TODODIV20)과 공유선(TODODIV10) 분리 후 SANCTN_SN 오름차순 정렬
			List<Map<String, String>> apprList = new ArrayList<>();
			List<Map<String, String>> refList = new ArrayList<>();
			for (Map<String, String> row : wb20Lines) {
				if ("TODODIV10".equals(row.get("todoDiv1CodeId")) || "공유".equals(row.get("gb"))) {
					refList.add(row);
				} else {
					apprList.add(row);
				}
			}

			// 결재선 순서 보장: TODODIV2190 (일반결재 1,2,3...) -> TODODIV2191 (관리부서결재 1,2,3...)
			Collections.sort(apprList, new Comparator<Map<String, String>>() {
				@Override
				public int compare(Map<String, String> o1, Map<String, String> o2) {
					int g1 = getApprovalGroupPriority(o1.get("todoDiv2CodeId"));
					int g2 = getApprovalGroupPriority(o2.get("todoDiv2CodeId"));
					if (g1 != g2) {
						return Integer.compare(g1, g2);
					}
					int s1 = parseIntSafe(o1.get("sanctnSn"));
					int s2 = parseIntSafe(o2.get("sanctnSn"));
					return Integer.compare(s1, s2);
				}
			});

			// 공유선 순서 보장: TODODIV1190 (일반공유 1,2,3...) -> TODODIV1191 (관리부서공유 1,2,3...)
			Collections.sort(refList, new Comparator<Map<String, String>>() {
				@Override
				public int compare(Map<String, String> o1, Map<String, String> o2) {
					int g1 = getApprovalGroupPriority(o1.get("todoDiv2CodeId"));
					int g2 = getApprovalGroupPriority(o2.get("todoDiv2CodeId"));
					if (g1 != g2) {
						return Integer.compare(g1, g2);
					}
					int s1 = parseIntSafe(o1.get("sanctnSn"));
					int s2 = parseIntSafe(o2.get("sanctnSn"));
					return Integer.compare(s1, s2);
				}
			});

			List<Map<String, Object>> amLineList = new ArrayList<>();
			for (Map<String, String> row : apprList) {
				Map<String, Object> amLine = new HashMap<>();
				amLine.put("approverId", row.get("todoId"));
				amLine.put("approverNm", hasText(row.get("todoNm")) ? row.get("todoNm") : row.get("name"));
				amLine.put("deptId", row.get("deptId"));
				amLine.put("lineSeq", row.get("sanctnSn"));
					String lineType = row.get("lineType");
					if (lineType == null || lineType.trim().isEmpty()) {
						lineType = "APPR";
					}
					amLine.put("lineType", lineType);
					amLine.put("wb20TodoKey", row.get("todoKey"));
					amLine.put("wb20CoCd", row.get("coCd"));
					amLine.put("wb20TodoNo", row.get("todoNo"));
					amLine.put("wb20SanctnSn", row.get("sanctnSn"));
					amLine.put("wb20Div1CodeId", row.get("todoDiv1CodeId"));
					amLine.put("wb20Div2CodeId", row.get("todoDiv2CodeId"));
				amLine.put("sourceApproved", "Y".equalsIgnoreCase(row.get("sanctnSttus")) ? "Y" : "N");
				amLineList.add(amLine);
			}

			for (Map<String, String> row : refList) {
				Map<String, Object> amLine = new HashMap<>();
				amLine.put("approverId", row.get("todoId"));
				amLine.put("approverNm", hasText(row.get("todoNm")) ? row.get("todoNm") : row.get("name"));
				amLine.put("deptId", row.get("deptId"));
					amLine.put("lineSeq", row.get("sanctnSn"));
					String lineType = row.get("lineType");
					if (lineType == null || lineType.trim().isEmpty()) {
						lineType = "REF";
					}
					amLine.put("lineType", lineType);
					amLine.put("wb20TodoKey", row.get("todoKey"));
					amLine.put("wb20CoCd", row.get("coCd"));
					amLine.put("wb20TodoNo", row.get("todoNo"));
					amLine.put("wb20SanctnSn", row.get("sanctnSn"));
					amLine.put("wb20Div1CodeId", row.get("todoDiv1CodeId"));
					amLine.put("wb20Div2CodeId", row.get("todoDiv2CodeId"));
				amLine.put("sourceApproved", "N");
				amLineList.add(amLine);
			}

			if (amLineList.isEmpty()) {
				return;
			}

			int autoApprovedCount = 0;
			for (Map<String, Object> line : amLineList) {
				if (!"Y".equals(line.get("sourceApproved"))) break;
				autoApprovedCount++;
			}

			String applicantId = resolveOriginalRequesterId(paramMap);
			if (!hasText(applicantId)) {
				applicantId = paramMap.get("reqId");
			}
			if (!hasText(applicantId)) {
				applicantId = paramMap.get("userId");
			}

			String applicantNm = paramMap.get("reqNm");
			if (!hasText(applicantNm)) {
				applicantNm = paramMap.get("userNm");
			}

			String deptNm = paramMap.get("deptNm");
			String levelNm = paramMap.get("levelNm");

			if (hasText(applicantId) && (!hasText(applicantNm) || !hasText(deptNm) || !hasText(levelNm))) {
				Map<String, String> uParam = new HashMap<>();
				uParam.put("userId", applicantId);
				Map<String, String> uInfo = cm06Mapper.selectUserInfo(uParam);
				if (uInfo != null) {
					if (!hasText(applicantNm)) applicantNm = uInfo.get("name");
					if (!hasText(deptNm)) deptNm = uInfo.get("deptNm");
					if (!hasText(levelNm)) levelNm = uInfo.get("levelNm");
				}
			}

			Map<String, String> docIdParam = new HashMap<>();
			docIdParam.put("tripReqNo", tripReqNo);
			docIdParam.put("coCd", coCd);
			String existingDocId = pm51Mapper.selectAmDocIdByTripReqNo(docIdParam);

			Map<String, Object> amParam = new HashMap<>();
			if (hasText(existingDocId)) {
				amParam.put("docId", existingDocId);
			}
			amParam.put("coCd", coCd);
			amParam.put("userId", applicantId);
			amParam.put("userNm", applicantNm);
			amParam.put("deptNm", deptNm);
			amParam.put("levelNm", levelNm);
			amParam.put("docTitle", buildTripReqApprovalTitle(paramMap));
			amParam.put("formCd", "PM5101");
			amParam.put("formVer", 1);
			amParam.put("erpBizType", "PM51");
			amParam.put("erpBizKey", tripReqNo);
			amParam.put("docDataJson", new GsonBuilder().disableHtmlEscaping().create().toJson(paramMap));
			amParam.put("docRenderHtml", buildTripReqApprovalHtml(paramMap));
			amParam.put("pgmId", "PM5101P01");
			amParam.put("todoDiv2CodeId", amLineList.get(0).get("wb20Div2CodeId"));
			amParam.put("lineList", amLineList);
			amParam.put("autoApprovedCount", autoApprovedCount);

			if ("Y".equals(paramMap.get("payMode"))) {
				// 지급/경비 저장은 결재선 변경이나 재상신이 아니다. 순번·승인상태·알림을 유지한다.
				if (hasText(existingDocId)) {
					am11Svc.updateApprovalDocContent(amParam);
				}
				return;
			}

			Map<String, Object> amResult = am11Svc.submitApproval(amParam);
			if (!"200".equals(String.valueOf(amResult.get("resultCode")))) {
				if (amParam.get("docId") != null) {
					amParam.put("changeReason", "PM51 출장신청서 수정 동기화");
					am11Svc.changeApprovalLines(amParam);
				} else {
					throw new IllegalStateException("AM 결재문서 자동등록 실패: " + amResult.get("resultMessage"));
				}
			}
		} catch (Exception e) {
			if (e instanceof RuntimeException) {
				throw (RuntimeException) e;
			}
			throw new RuntimeException("전자결재 문서 연동 중 오류가 발생했습니다: " + e.getMessage(), e);
		}
	}

	private String buildTripReqApprovalTitle(Map<String, String> paramMap) {
		String applicant = paramMap.get("reqNm");
		if (!hasText(applicant)) applicant = paramMap.get("userNm");
		if (!hasText(applicant)) applicant = paramMap.get("reqId");
		if (!hasText(applicant)) applicant = "";
		String tripPlace = paramMap.get("tripPlace");
		if (hasText(tripPlace)) {
			return applicant.trim() + " 출장신청서 (" + tripPlace.trim() + ")";
		}
		return applicant.trim() + " 출장신청서";
	}

	// 공통코드 코드값 -> 코드명 변환 (전자결재 문서 표시용). 조회 실패 시 원본 코드값 반환.
	private String resolveCodeNm(String codeId) {
		if (!hasText(codeId)) return "";
		try {
			Map<String, String> codeMap = new HashMap<>();
			codeMap.put("codeId", codeId);
			Map<String, String> codeDetail = cm05Svc.selectCodeInfo(codeMap);
			if (codeDetail != null && hasText(codeDetail.get("codeNm"))) {
				return codeDetail.get("codeNm");
			}
		} catch (Exception e) {
			logger.warn("공통코드 코드명 조회 실패: codeId={}, error={}", codeId, e.getMessage());
		}
		return codeId;
	}

	private String buildTripReqApprovalHtml(Map<String, String> paramMap) {
		String reqDt = formatDateDisplay(paramMap.get("reqDt"));
		if (!hasText(reqDt)) {
			reqDt = formatDateDisplay(paramMap.get("creatDttm"));
		}
		if (!hasText(reqDt)) {
			reqDt = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date());
		}
		String reqNm = hasText(paramMap.get("reqNm")) ? paramMap.get("reqNm") : paramMap.get("userNm");
		String pmNm = paramMap.get("pmNm");
		String salesCd = paramMap.get("salesCd");
		String clntPjtNm = hasText(paramMap.get("clntPjtNm")) ? paramMap.get("clntPjtNm") : paramMap.get("clntPjt");
		String tripDiv = paramMap.get("tripDiv");
		String tripNationNm = paramMap.get("tripNationNm");
		String tripPlace = paramMap.get("tripPlace");
		String tripStDtm = formatDateDisplay(paramMap.get("tripStDtm"));
		String tripEdDtm = formatDateDisplay(paramMap.get("tripEdDtm"));
		String equipNm = paramMap.get("equipNm");
		String tripPurpose = paramMap.get("tripPurpose");

		StringBuilder html = new StringBuilder();
		html.append("<div class=\"approval-document\" style=\"font-size: 13px; line-height: 1.6;\">");
		html.append("<h3 style=\"text-align: center; margin-bottom: 20px; font-weight: bold;\">출장신청서</h3>");
		html.append("<table class=\"table table-bordered\" style=\"width: 100%; border-collapse: collapse;\">");
		html.append("<colgroup><col style=\"width: 15%;\"><col style=\"width: 35%;\"><col style=\"width: 15%;\"><col style=\"width: 35%;\"></colgroup>");
		html.append("<tr><th>신청서번호</th><td>").append(escapeHtml(paramMap.get("tripReqNo"))).append("</td>");
		html.append("<th>신청일자</th><td>").append(escapeHtml(reqDt)).append("</td></tr>");
		html.append("<tr><th>신청인</th><td>").append(escapeHtml(reqNm)).append("</td>");
		html.append("<th>영업PM</th><td>").append(escapeHtml(pmNm)).append("</td></tr>");
		html.append("<tr><th>Sales Code</th><td>").append(escapeHtml(salesCd)).append("</td>");
		html.append("<th>프로젝트명</th><td>").append(escapeHtml(clntPjtNm)).append("</td></tr>");

		// 참여 프로젝트 목록 조회 및 렌더
		List<Map<String, String>> projectList = null;
		try {
			String tripReqNo = paramMap.get("tripReqNo");
			if (hasText(tripReqNo)) {
				Map<String, String> qMap = new HashMap<>();
				qMap.put("tripReqNo", tripReqNo);
				projectList = pm51Mapper.selectTripReqD03(qMap);
			}
		} catch (Exception e) {
			logger.warn("출장신청서 참여 프로젝트 조회 실패: tripReqNo={}, error={}", paramMap.get("tripReqNo"), e.getMessage());
		}
		String projectTableHtml = buildProjectListTable(projectList);
		if (!projectTableHtml.isEmpty()) {
			html.append("<tr><th>참여 프로젝트</th><td colspan=\"3\">").append(projectTableHtml).append("</td></tr>");
		}

		html.append("<tr><th>출장구분</th><td>").append(escapeHtml(resolveCodeNm(tripDiv)));
		if (hasText(tripNationNm)) {
			html.append(" (").append(escapeHtml(tripNationNm)).append(")");
		}
		html.append("</td><th>출장기간</th><td>").append(escapeHtml(tripStDtm));
		if (hasText(tripStDtm) || hasText(tripEdDtm)) {
			html.append(" ~ ").append(escapeHtml(tripEdDtm));
		}
		html.append("</td></tr>");
		html.append("<tr><th>출장지</th><td colspan=\"3\">").append(escapeHtml(tripPlace)).append("</td></tr>");
		html.append("<tr><th>장비명</th><td colspan=\"3\">").append(escapeHtml(equipNm)).append("</td></tr>");
		html.append("<tr><th>출장목적</th><td colspan=\"3\" style=\"white-space: pre-wrap;\">").append(escapeHtml(tripPurpose)).append("</td></tr>");
		String custSprtTxt = paramMap.get("custSprtTxt");
		if (hasText(custSprtTxt)) {
			html.append("<tr><th>고객지원사항</th><td colspan=\"3\" style=\"white-space: pre-wrap;\">").append(escapeHtml(custSprtTxt)).append("</td></tr>");
		}

		// 출장자별 기간 조회 및 렌더
		List<Map<String, String>> travelerList = null;
		try {
			String tripReqNo = paramMap.get("tripReqNo");
			if (hasText(tripReqNo)) {
				Map<String, String> qMap = new HashMap<>();
				qMap.put("tripReqNo", tripReqNo);
				travelerList = pm51Mapper.selectTripReqD01(qMap);
			}
		} catch (Exception e) {
			logger.warn("출장신청서 출장자 조회 실패: tripReqNo={}, error={}", paramMap.get("tripReqNo"), e.getMessage());
		}
		if (travelerList != null && !travelerList.isEmpty()) {
			html.append("<tr><th>출장자</th><td colspan=\"3\"><table class=\"table table-bordered\" style=\"width:100%; table-layout:fixed; border-collapse:collapse; margin-bottom:0; word-break:break-word;\">");
			html.append("<colgroup><col style=\"width:18%;\"><col style=\"width:20%;\"><col style=\"width:14%;\"><col style=\"width:48%;\"></colgroup>");
			html.append("<tr><th>성명</th><th>소속</th><th>직급</th><th>출장기간</th></tr>");
			for (Map<String, String> traveler : travelerList) {
				String travelerPeriod = "";
				String stDtm = traveler.get("tripStDtm");
				String edDtm = traveler.get("tripEdDtm");
				if (hasText(stDtm) || hasText(edDtm)) {
					travelerPeriod = formatDateDisplay(stDtm);
					if (hasText(edDtm)) {
						travelerPeriod += " ~ " + formatDateDisplay(edDtm);
					}
				}
				html.append("<tr><td>").append(escapeHtml(traveler.get("userNm"))).append("</td>");
				html.append("<td>").append(escapeHtml(traveler.get("deptNm"))).append("</td>");
				html.append("<td>").append(escapeHtml(traveler.get("positionNm"))).append("</td>");
				html.append("<td>").append(escapeHtml(travelerPeriod)).append("</td></tr>");
			}
			html.append("</table></td></tr>");
		}

		html.append("</table></div>");
		return html.toString();
	}

	private void syncTripRptToAm(Map<String, String> paramMap) {
		try {
			String tripRptNo = paramMap.get("tripRptNo");
			if (!hasText(tripRptNo)) {
				tripRptNo = paramMap.get("reqNo");
			}
			if (!hasText(tripRptNo)) {
				return;
			}

			String coCd = hasText(paramMap.get("coCd")) ? paramMap.get("coCd") : "GUN";

			Map<String, String> enrichedMap = enrichTripRptAmMap(paramMap);
			for (Map.Entry<String, String> entry : enrichedMap.entrySet()) {
				if (!hasText(paramMap.get(entry.getKey())) && hasText(entry.getValue())) {
					paramMap.put(entry.getKey(), entry.getValue());
				}
			}

			Map<String, String> wb20Query = new HashMap<>();
			wb20Query.put("todoNo", tripRptNo);
			wb20Query.put("coCd", coCd);
			List<Map<String, String>> wb20Lines = wb20Svc.selectGetApprovalList(wb20Query);
			if (wb20Lines == null || wb20Lines.isEmpty()) {
				return;
			}

			// 결재선(TODODIV20)과 공유선(TODODIV10) 분리
			List<Map<String, String>> apprList = new ArrayList<>();
			List<Map<String, String>> refList = new ArrayList<>();
			for (Map<String, String> row : wb20Lines) {
				if ("TODODIV10".equals(row.get("todoDiv1CodeId")) || "공유".equals(row.get("gb"))) {
					refList.add(row);
				} else {
					apprList.add(row);
				}
			}

			// 결재선 순서 보장: TODODIV2200 (일반결재 1,2,3...) -> TODODIV2201 (관리부서결재 1,2,3...)
			Collections.sort(apprList, new Comparator<Map<String, String>>() {
				@Override
				public int compare(Map<String, String> o1, Map<String, String> o2) {
					int g1 = getApprovalGroupPriority(o1.get("todoDiv2CodeId"));
					int g2 = getApprovalGroupPriority(o2.get("todoDiv2CodeId"));
					if (g1 != g2) {
						return Integer.compare(g1, g2);
					}
					int s1 = parseIntSafe(o1.get("sanctnSn"));
					int s2 = parseIntSafe(o2.get("sanctnSn"));
					return Integer.compare(s1, s2);
				}
			});

			// 공유선 순서 보장: TODODIV1200 (일반공유 1,2,3...) -> TODODIV1201 (관리부서공유 1,2,3...)
			Collections.sort(refList, new Comparator<Map<String, String>>() {
				@Override
				public int compare(Map<String, String> o1, Map<String, String> o2) {
					int g1 = getApprovalGroupPriority(o1.get("todoDiv2CodeId"));
					int g2 = getApprovalGroupPriority(o2.get("todoDiv2CodeId"));
					if (g1 != g2) {
						return Integer.compare(g1, g2);
					}
					int s1 = parseIntSafe(o1.get("sanctnSn"));
					int s2 = parseIntSafe(o2.get("sanctnSn"));
					return Integer.compare(s1, s2);
				}
			});

			List<Map<String, Object>> amLineList = new ArrayList<>();
			for (Map<String, String> row : apprList) {
				Map<String, Object> amLine = new HashMap<>();
				amLine.put("approverId", row.get("todoId"));
				amLine.put("approverNm", hasText(row.get("todoNm")) ? row.get("todoNm") : row.get("name"));
				amLine.put("deptId", row.get("deptId"));
				amLine.put("lineSeq", row.get("sanctnSn"));
				String lineType = row.get("lineType");
				if (lineType == null || lineType.trim().isEmpty()) {
					lineType = "APPR";
				}
				amLine.put("lineType", lineType);
				amLine.put("wb20TodoKey", row.get("todoKey"));
				amLine.put("wb20CoCd", row.get("coCd"));
				amLine.put("wb20TodoNo", row.get("todoNo"));
				amLine.put("wb20SanctnSn", row.get("sanctnSn"));
				amLine.put("wb20Div1CodeId", row.get("todoDiv1CodeId"));
				amLine.put("wb20Div2CodeId", row.get("todoDiv2CodeId"));
				amLine.put("sourceApproved", "Y".equalsIgnoreCase(row.get("sanctnSttus")) ? "Y" : "N");
				amLineList.add(amLine);
			}

			for (Map<String, String> row : refList) {
				Map<String, Object> amLine = new HashMap<>();
				amLine.put("approverId", row.get("todoId"));
				amLine.put("approverNm", hasText(row.get("todoNm")) ? row.get("todoNm") : row.get("name"));
				amLine.put("deptId", row.get("deptId"));
				amLine.put("lineSeq", row.get("sanctnSn"));
				String lineType = row.get("lineType");
				if (lineType == null || lineType.trim().isEmpty()) {
					lineType = "REF";
				}
				amLine.put("lineType", lineType);
				amLine.put("wb20TodoKey", row.get("todoKey"));
				amLine.put("wb20CoCd", row.get("coCd"));
				amLine.put("wb20TodoNo", row.get("todoNo"));
				amLine.put("wb20SanctnSn", row.get("sanctnSn"));
				amLine.put("wb20Div1CodeId", row.get("todoDiv1CodeId"));
				amLine.put("wb20Div2CodeId", row.get("todoDiv2CodeId"));
				amLine.put("sourceApproved", "N");
				amLineList.add(amLine);
			}

			if (amLineList.isEmpty()) {
				return;
			}

			int autoApprovedCount = 0;
			for (Map<String, Object> line : amLineList) {
				if (!"Y".equals(line.get("sourceApproved"))) break;
				autoApprovedCount++;
			}

			String applicantId = resolveOriginalRequesterId(paramMap);
			if (!hasText(applicantId)) applicantId = paramMap.get("reqId");
			if (!hasText(applicantId)) applicantId = paramMap.get("userId");

			String applicantNm = paramMap.get("reqNm");
			if (!hasText(applicantNm)) applicantNm = paramMap.get("userNm");

			String deptNm = paramMap.get("deptNm");
			String levelNm = paramMap.get("levelNm");

			if (hasText(applicantId) && (!hasText(applicantNm) || !hasText(deptNm) || !hasText(levelNm))) {
				Map<String, String> uParam = new HashMap<>();
				uParam.put("userId", applicantId);
				Map<String, String> uInfo = cm06Mapper.selectUserInfo(uParam);
				if (uInfo != null) {
					if (!hasText(applicantNm)) applicantNm = uInfo.get("name");
					if (!hasText(deptNm)) deptNm = uInfo.get("deptNm");
					if (!hasText(levelNm)) levelNm = uInfo.get("levelNm");
				}
			}

			Map<String, String> docIdParam = new HashMap<>();
			docIdParam.put("tripReqNo", tripRptNo);
			docIdParam.put("coCd", coCd);
			String existingDocId = pm51Mapper.selectAmDocIdByTripReqNo(docIdParam);

			Map<String, Object> amParam = new HashMap<>();
			if (hasText(existingDocId)) {
				amParam.put("docId", existingDocId);
			}
			amParam.put("coCd", coCd);
			amParam.put("userId", applicantId);
			amParam.put("userNm", applicantNm);
			amParam.put("deptNm", deptNm);
			amParam.put("levelNm", levelNm);
			amParam.put("docTitle", buildTripRptApprovalTitle(paramMap));
			amParam.put("formCd", "PM5102");
			amParam.put("formVer", 1);
			amParam.put("erpBizType", "PM52");
			amParam.put("erpBizKey", tripRptNo);
			amParam.put("docDataJson", new GsonBuilder().disableHtmlEscaping().create().toJson(paramMap));
			amParam.put("docRenderHtml", buildTripRptApprovalHtml(paramMap));
			amParam.put("pgmId", "PM5102P01");
			amParam.put("lineList", amLineList);
			amParam.put("autoApprovedCount", autoApprovedCount);

			Map<String, Object> amResult = am11Svc.submitApproval(amParam);
			if (!"200".equals(String.valueOf(amResult.get("resultCode")))) {
				if (amParam.get("docId") != null) {
					amParam.put("changeReason", "PM51 출장복명서 수정 동기화");
					am11Svc.changeApprovalLines(amParam);
				} else {
					throw new IllegalStateException("AM 복명서 결재문서 자동등록 실패: " + amResult.get("resultMessage"));
				}
			}
		} catch (Exception e) {
			if (e instanceof RuntimeException) {
				throw (RuntimeException) e;
			}
			throw new RuntimeException("전자결재 복명서 문서 연동 중 오류가 발생했습니다: " + e.getMessage(), e);
		}
	}

	private String buildTripRptApprovalTitle(Map<String, String> paramMap) {
		String applicant = paramMap.get("reqNm");
		if (!hasText(applicant)) applicant = paramMap.get("userNm");
		if (!hasText(applicant)) applicant = paramMap.get("reqId");
		if (!hasText(applicant)) applicant = "";
		String tripPlace = paramMap.get("tripPlace");
		if (hasText(tripPlace)) {
			return applicant.trim() + " 출장복명서 (" + tripPlace.trim() + ")";
		}
		return applicant.trim() + " 출장복명서";
	}

	private String strVal(Map<?, ?> map, String key) {
		if (map == null || key == null) return "";
		Object val = map.get(key);
		return val != null ? String.valueOf(val) : "";
	}

	private void mergeIfBlank(Map<String, String> target, Map<?, ?> source) {
		if (target == null || source == null) return;
		for (Map.Entry<?, ?> entry : source.entrySet()) {
			if (entry.getKey() == null || entry.getValue() == null) continue;
			String key = String.valueOf(entry.getKey());
			if (!hasText(target.get(key))) {
				String val = String.valueOf(entry.getValue());
				if (hasText(val)) {
					target.put(key, val);
				}
			}
		}
	}

	private boolean isOutSrcTraveler(Map<?, ?> traveler) {
		if (traveler == null) return false;
		String outSrcYn = strVal(traveler, "outSrcYn").trim();
		String deptNm = strVal(traveler, "deptNm").trim();
		String userId = strVal(traveler, "userId").trim();
		return "외주".equals(outSrcYn) || "Y".equalsIgnoreCase(outSrcYn)
				|| "외주".equals(deptNm) || userId.startsWith("OUTSRC");
	}

	// 출장복명서 AM 문서 생성/갱신용 마스터 정보 보강:
	// TB_PM52M01(복명서 출장목적 등 우선) -> TB_PM51M01(영업PM/프로젝트/출장구분/국가명/출장지 등) 순으로 병합한다.
	private Map<String, String> enrichTripRptAmMap(Map<String, String> sourceMap) {
		Map<String, String> enriched = new HashMap<>();
		if (sourceMap != null) {
			for (Map.Entry<?, ?> entry : ((Map<?, ?>) sourceMap).entrySet()) {
				if (entry.getKey() != null && entry.getValue() != null) {
					enriched.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
				}
			}
		}
		String tripRptNo = hasText(enriched.get("tripRptNo")) ? enriched.get("tripRptNo") : enriched.get("reqNo");
		if (hasText(tripRptNo)) {
			enriched.put("tripRptNo", tripRptNo);
			try {
				Map<String, String> qMap = new HashMap<>();
				qMap.put("tripRptNo", tripRptNo);
				Map<String, String> m02 = pm51Mapper.selectTripRptM01(qMap);
				if (m02 != null) {
					mergeIfBlank(enriched, (Map<?, ?>) m02);
				}
			} catch (Exception e) {
				logger.warn("출장복명서 마스터 정보 백필 실패: tripRptNo={}, error={}", tripRptNo, e.getMessage());
			}
		}
		// 복명내용은 출장복명서의 출장목적(TB_PM52M01.TRIP_PURPOSE)을 우선 보존한다.
		String rptTripPurpose = enriched.get("tripPurpose");
		if (hasText(rptTripPurpose)) {
			enriched.put("rptContent", rptTripPurpose);
		}
		String tripReqNo = enriched.get("tripReqNo");
		if (hasText(tripReqNo)) {
			try {
				Map<String, String> reqParam = new HashMap<>();
				reqParam.put("tripReqNo", tripReqNo);
				Map<String, String> reqM01 = pm51Mapper.selectTripReqM01(reqParam);
				if (reqM01 != null) {
					mergeIfBlank(enriched, (Map<?, ?>) reqM01);
				}
			} catch (Exception e) {
				logger.warn("출장복명서 원천 출장신청서 조회 실패: tripRptNo={}, tripReqNo={}, error={}", tripRptNo, tripReqNo, e.getMessage());
			}
		}
		if (!hasText(enriched.get("rptContent")) && hasText(enriched.get("tripPurpose"))) {
			enriched.put("rptContent", enriched.get("tripPurpose"));
		}
		return enriched;
	}

	private String buildTripRptApprovalHtml(Map<String, String> paramMap) {
		Map<String, String> data = enrichTripRptAmMap(paramMap);
		String tripRptNo = data.get("tripRptNo");
		String tripReqNo = data.get("tripReqNo");

		String rptDt = formatDateDisplay(data.get("rptDt"));
		if (!hasText(rptDt)) {
			rptDt = formatDateDisplay(data.get("creatDttm"));
		}
		if (!hasText(rptDt)) {
			rptDt = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date());
		}

		// 참여 프로젝트 목록 조회 (복명서 D03 우선, 없으면 신청서 D03 폴백)
		List<Map<String, String>> projectList = null;
		try {
			if (hasText(tripRptNo)) {
				Map<String, String> qMap = new HashMap<>();
				qMap.put("tripRptNo", tripRptNo);
				projectList = pm51Mapper.selectTripRptD03(qMap);
			}
			if ((projectList == null || projectList.isEmpty()) && hasText(tripReqNo)) {
				Map<String, String> qMap = new HashMap<>();
				qMap.put("tripReqNo", tripReqNo);
				projectList = pm51Mapper.selectTripReqD03(qMap);
			}
		} catch (Exception e) {
			logger.warn("출장복명서 참여 프로젝트 조회 실패: tripRptNo={}, error={}", tripRptNo, e.getMessage());
		}

		// 출장자 목록 조회 (복명서 D02 우선, 없으면 신청서 D01 폴백)
		List<Map<String, String>> travelerList = null;
		try {
			if (hasText(tripRptNo)) {
				Map<String, String> qMap = new HashMap<>();
				qMap.put("tripRptNo", tripRptNo);
				travelerList = pm51Mapper.selectTripRptD02(qMap);
			}
			if ((travelerList == null || travelerList.isEmpty()) && hasText(tripReqNo)) {
				Map<String, String> qMap = new HashMap<>();
				qMap.put("tripReqNo", tripReqNo);
				travelerList = pm51Mapper.selectTripReqD01(qMap);
			}
		} catch (Exception e) {
			logger.warn("출장복명서 출장자 조회 실패: tripRptNo={}, error={}", tripRptNo, e.getMessage());
		}

		// 출장자 요약(다수인 경우 전체 성명 표기)
		String reqNm = hasText(data.get("reqNm")) ? data.get("reqNm") : data.get("userNm");
		String travelerSummary = reqNm;
		if (travelerList != null && !travelerList.isEmpty()) {
			Set<String> nameSet = new java.util.LinkedHashSet<>();
			for (Map<?, ?> t : travelerList) {
				String nm = strVal(t, "userNm").trim();
				if (!hasText(nm)) nm = strVal(t, "userId").trim();
				if (hasText(nm)) nameSet.add(nm);
			}
			if (!nameSet.isEmpty()) {
				travelerSummary = String.join(", ", nameSet);
			}
		}

		// 영업PM / Sales Code / 프로젝트명: 마스터 누락 시 참여 프로젝트 목록에서 보강
		String pmNm = data.get("pmNm");
		String salesCd = data.get("salesCd");
		String clntPjtNm = data.get("clntPjtNm");
		if (projectList != null && !projectList.isEmpty()) {
			if (!hasText(pmNm)) {
				Set<String> pmSet = new java.util.LinkedHashSet<>();
				for (Map<?, ?> p : projectList) {
					String v = strVal(p, "pmNm").trim();
					if (hasText(v)) pmSet.add(v);
				}
				if (!pmSet.isEmpty()) pmNm = String.join(", ", pmSet);
			}
			if (!hasText(salesCd)) {
				Set<String> scSet = new java.util.LinkedHashSet<>();
				for (Map<?, ?> p : projectList) {
					String v = strVal(p, "salesCd").trim();
					if (hasText(v)) scSet.add(v);
				}
				if (!scSet.isEmpty()) salesCd = String.join(", ", scSet);
			}
			if (!hasText(clntPjtNm)) {
				Set<String> pjtSet = new java.util.LinkedHashSet<>();
				for (Map<?, ?> p : projectList) {
					String v = strVal(p, "clntPjtNm").trim();
					if (!hasText(v)) v = resolveCodeNm(strVal(p, "clntPjt").trim());
					if (hasText(v)) pjtSet.add(v);
				}
				if (!pjtSet.isEmpty()) clntPjtNm = String.join(", ", pjtSet);
			}
		}
		if (!hasText(clntPjtNm) && hasText(data.get("clntPjt"))) {
			clntPjtNm = resolveCodeNm(data.get("clntPjt"));
		}

		// 실제출장기간 (마스터 누락 시 출장자 일정 최소/최대값으로 보강)
		String actStDtm = formatDateDisplay(data.get("actStDtm"));
		String actEdDtm = formatDateDisplay(data.get("actEdDtm"));
		if ((!hasText(actStDtm) || !hasText(actEdDtm)) && travelerList != null && !travelerList.isEmpty()) {
			String minSt = "";
			String maxEd = "";
			for (Map<?, ?> t : travelerList) {
				String s = formatDateDisplay(strVal(t, "tripStDtm"));
				String e = formatDateDisplay(strVal(t, "tripEdDtm"));
				if (hasText(s) && (!hasText(minSt) || s.compareTo(minSt) < 0)) minSt = s;
				if (hasText(e) && (!hasText(maxEd) || e.compareTo(maxEd) > 0)) maxEd = e;
			}
			if (!hasText(actStDtm)) actStDtm = minSt;
			if (!hasText(actEdDtm)) actEdDtm = maxEd;
		}

		// 출장지: 국내/해외 구분(+해외 국가명)과 함께 표기
		String tripDiv = data.get("tripDiv");
		String tripDivNm = resolveCodeNm(tripDiv);
		if (!hasText(tripDivNm)) {
			if ("PM51DIV10".equals(tripDiv)) tripDivNm = "국내";
			else if ("PM51DIV20".equals(tripDiv)) tripDivNm = "해외";
		}
		String tripNationNm = data.get("tripNationNm");
		String tripPlace = data.get("tripPlace");
		StringBuilder tripPlaceDisplay = new StringBuilder();
		if (hasText(tripDivNm)) {
			tripPlaceDisplay.append("[").append(tripDivNm.trim());
			if (hasText(tripNationNm)) {
				tripPlaceDisplay.append(" - ").append(tripNationNm.trim());
			}
			tripPlaceDisplay.append("]");
		}
		if (hasText(tripPlace)) {
			if (tripPlaceDisplay.length() > 0) {
				tripPlaceDisplay.append(" ");
			}
			tripPlaceDisplay.append(tripPlace.trim());
		}

		// 복명내용: 출장복명서의 출장목적(TB_PM52M01.TRIP_PURPOSE)을 그대로 반영
		String rptContent = hasText(data.get("tripPurpose")) ? data.get("tripPurpose") : data.get("rptContent");
		String tripResult = data.get("tripResult");
		String specialNote = data.get("specialNote");
		String extendRsn = data.get("extendRsn");

		StringBuilder html = new StringBuilder();
		html.append("<div class=\"approval-document\" style=\"font-size: 13px; line-height: 1.6;\">");
		html.append("<h3 style=\"text-align: center; margin-bottom: 20px; font-weight: bold;\">출장복명서</h3>");
		html.append("<table class=\"table table-bordered\" style=\"width: 100%; border-collapse: collapse;\">");
		html.append("<colgroup><col style=\"width: 15%;\"><col style=\"width: 35%;\"><col style=\"width: 15%;\"><col style=\"width: 35%;\"></colgroup>");
		html.append("<tr><th>복명서번호</th><td>").append(escapeHtml(tripRptNo)).append("</td>");
		html.append("<th>복명일자</th><td>").append(escapeHtml(rptDt)).append("</td></tr>");
		html.append("<tr><th>출장자</th><td>").append(escapeHtml(travelerSummary)).append("</td>");
		html.append("<th>영업PM</th><td>").append(escapeHtml(pmNm)).append("</td></tr>");
		html.append("<tr><th>Sales Code</th><td>").append(escapeHtml(salesCd)).append("</td>");
		html.append("<th>프로젝트명</th><td>").append(escapeHtml(clntPjtNm)).append("</td></tr>");

		String projectTableHtml = buildProjectListTable(projectList);
		if (!projectTableHtml.isEmpty()) {
			html.append("<tr><th>참여 프로젝트</th><td colspan=\"3\">").append(projectTableHtml).append("</td></tr>");
		}

		html.append("<tr><th>실제출장기간</th><td colspan=\"3\">").append(escapeHtml(actStDtm));
		if (hasText(actStDtm) || hasText(actEdDtm)) {
			html.append(" ~ ").append(escapeHtml(actEdDtm));
		}
		html.append("</td></tr>");

		// 출장자별 일정 표기 (여러 명인 경우 포함 각 출장자의 직원/외주 구분·소속·직급·개별 일정 표시)
		if (travelerList != null && !travelerList.isEmpty()) {
			html.append("<tr><th>출장자별 일정</th><td colspan=\"3\"><table class=\"table table-bordered\" style=\"width:100%; table-layout:fixed; border-collapse:collapse; margin-bottom:0; word-break:break-word;\">");
			html.append("<colgroup><col style=\"width:10%;\"><col style=\"width:16%;\"><col style=\"width:18%;\"><col style=\"width:12%;\"><col style=\"width:44%;\"></colgroup>");
			html.append("<tr><th>구분</th><th>성명</th><th>소속</th><th>직급</th><th>실제출장기간</th></tr>");
			for (Map<?, ?> traveler : travelerList) {
				String empDiv = isOutSrcTraveler(traveler) ? "외주" : "직원";
				String stDtm = strVal(traveler, "tripStDtm");
				String edDtm = strVal(traveler, "tripEdDtm");
				String travelerPeriod = "";
				if (hasText(stDtm) || hasText(edDtm)) {
					travelerPeriod = formatDateTimeDisplay(stDtm);
					if (hasText(edDtm)) {
						travelerPeriod += " ~ " + formatDateTimeDisplay(edDtm);
					}
				}
				html.append("<tr><td style=\"text-align:center;\">").append(escapeHtml(empDiv)).append("</td>");
				html.append("<td>").append(escapeHtml(strVal(traveler, "userNm"))).append("</td>");
				html.append("<td>").append(escapeHtml(strVal(traveler, "deptNm"))).append("</td>");
				html.append("<td>").append(escapeHtml(strVal(traveler, "positionNm"))).append("</td>");
				html.append("<td>").append(escapeHtml(travelerPeriod)).append("</td></tr>");
			}
			html.append("</table></td></tr>");
		}

		html.append("<tr><th>출장지</th><td colspan=\"3\">").append(escapeHtml(tripPlaceDisplay.toString())).append("</td></tr>");
		html.append("<tr><th>복명내용</th><td colspan=\"3\" style=\"white-space: pre-wrap;\">").append(escapeHtml(rptContent)).append("</td></tr>");
		html.append("<tr><th>출장결과</th><td colspan=\"3\" style=\"white-space: pre-wrap;\">").append(escapeHtml(tripResult)).append("</td></tr>");
		html.append("<tr><th>특기사항</th><td colspan=\"3\" style=\"white-space: pre-wrap;\">").append(escapeHtml(specialNote)).append("</td></tr>");
		html.append("<tr><th>출장연장사유</th><td colspan=\"3\" style=\"white-space: pre-wrap;\">").append(escapeHtml(extendRsn)).append("</td></tr>");
		html.append("</table></div>");
		return html.toString();
	}

	private String formatDateTimeDisplay(String dtm) {
		if (!hasText(dtm)) return "";
		String digits = dtm.replaceAll("[^0-9]", "");
		if (digits.length() >= 12) {
			String datePart = digits.substring(0, 4) + "-" + digits.substring(4, 6) + "-" + digits.substring(6, 8);
			String hhmm = digits.substring(8, 12);
			if (!"0000".equals(hhmm)) {
				return datePart + " " + hhmm.substring(0, 2) + ":" + hhmm.substring(2, 4);
			}
			return datePart;
		}
		return formatDateDisplay(dtm);
	}

	private String formatDateDisplay(String dtm) {
		if (!hasText(dtm)) return "";
		String clean = dtm.trim().replace("-", "");
		if (clean.length() >= 8) {
			return clean.substring(0, 4) + "-" + clean.substring(4, 6) + "-" + clean.substring(6, 8);
		}
		return dtm;
	}

	private String escapeHtml(String value) {
		if (value == null) return "";
		return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
				.replace("\"", "&quot;").replace("'", "&#39;");
	}

	private int parseIntSafe(String val) {
		if (val == null || val.trim().isEmpty()) return 0;
		try {
			return Integer.parseInt(val.trim());
		} catch (Exception e) {
			return 0;
		}
	}

	private String buildProjectListTable(List<Map<String, String>> projectList) {
		if (projectList == null || projectList.isEmpty()) {
			return "";
		}
		StringBuilder sb = new StringBuilder();
		sb.append("<table class=\"table table-bordered\" style=\"width:100%; table-layout:fixed; border-collapse:collapse; margin-bottom:0; word-break:break-word;\">");
		sb.append("<colgroup><col style=\"width:16%;\"><col style=\"width:19%;\"><col style=\"width:18%;\"><col style=\"width:12%;\"><col style=\"width:25%;\"><col style=\"width:10%;\"></colgroup>");
		sb.append("<tr><th>프로젝트명</th><th>고객사</th><th>설비</th><th>PM</th><th>프로젝트기간</th><th>비고</th></tr>");
		for (Map<String, String> project : projectList) {
			String projectPeriod = "";
			String stDt = project.get("stDt");
			String edDt = project.get("edDt");
			if (hasText(stDt) || hasText(edDt)) {
				projectPeriod = formatDateDisplay(stDt);
				if (hasText(edDt)) {
					projectPeriod += " ~ " + formatDateDisplay(edDt);
				}
			}
			sb.append("<tr><td>").append(escapeHtml(project.get("clntPjtNm"))).append("</td>");
			sb.append("<td>").append(escapeHtml(project.get("clntNm"))).append("</td>");
			sb.append("<td>").append(escapeHtml(project.get("equipNm"))).append("</td>");
			sb.append("<td>").append(escapeHtml(project.get("pmNm"))).append("</td>");
			sb.append("<td>").append(escapeHtml(projectPeriod)).append("</td>");
			sb.append("<td>").append(escapeHtml(project.get("etc"))).append("</td></tr>");
		}
		sb.append("</table>");
		return sb.toString();
	}

	@Override
	public Map<String, Object> selectTripRptPaySummary(Map<String, String> paramMap) {
		Map<String, Object> result = new HashMap<>();
		result.put("expenseSums", pm51Mapper.selectTripRptPayExpenseSum(paramMap));
		result.put("eatCntSum", pm51Mapper.selectTripRptEatCntSum(paramMap));
		result.put("travelerExpenseSum", pm51Mapper.selectTripRptTravelerExpenseSum(paramMap));
		return result;
	}

	@Override
	public List<Map<String, Object>> selectTripExpenseStatusList(Map<String, Object> paramMap) {
		Object ids = paramMap.get("userIds");
		if (!(ids instanceof List) || ((List<?>) ids).isEmpty()) {
			return new ArrayList<>();
		}
		return pm51Mapper.selectTripExpenseStatusList(paramMap);
	}

	@Override
	public int updateTripExpenseStatus(Map<String, Object> paramMap) throws Exception {
		return pm51Mapper.updateTripExpenseStatus(paramMap);
	}

	@Override
	public int updateTripRptAcctSettle(Map<String, Object> paramMap) throws Exception {
		String tripRptNo = (String) paramMap.get("tripRptNo");
		String userId = (String) paramMap.get("userId");

		Map<String, String> m02Param = new HashMap<>();
		m02Param.put("tripRptNo", tripRptNo);
		Map<String, String> m02 = pm51Mapper.selectTripRptM01(m02Param);
		if (m02 == null) {
			throw new RuntimeException("출장복명서 정보를 찾을 수 없습니다.");
		}

		if (hasText(m02.get("tripReqNo"))) {
			Map<String, String> reqParam = new HashMap<>();
			reqParam.put("tripReqNo", m02.get("tripReqNo"));
			Map<String, String> m01 = pm51Mapper.selectTripReqM01(reqParam);
			if (m01 == null) {
				throw new RuntimeException("출장신청서 정보를 찾을 수 없습니다.");
			}
		}
		if (hasText(m02.get("payDt"))) {
			throw new RuntimeException("이미 지급완료 처리된 출장복명서는 수정할 수 없습니다.");
		}

		// 회계담당자 권한 검증
		String[] acctApprovers = selectAcctMngApproverIds();
		boolean isAcctUser = false;
		for (String approverId : acctApprovers) {
			if (hasText(approverId) && approverId.trim().equals(userId)) {
				isAcctUser = true;
				break;
			}
		}
		if (!isAcctUser) {
			throw new RuntimeException("회계담당자만 정산정보를 수정할 수 있습니다.");
		}

		// 정산 금액 저장
		int result = pm51Mapper.updateTripRptAcctSettle(paramMap);

		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		Map<String, String> delParam = new HashMap<>();
		delParam.put("tripRptNo", tripRptNo);
		pm51Mapper.deleteTripRptD01(delParam);

		// 출장자별 일비 및 일정 상세 (TB_PM52D02) 저장 (전송된 경우)
		if (paramMap.containsKey("rptTravelerArr")) {
			String rptTravelerArrStr = (String) paramMap.get("rptTravelerArr");
			if (hasText(rptTravelerArrStr)) {
				List<Map<String, String>> rptTravelerArr = gsonDtl.fromJson(rptTravelerArrStr, dtlMap);
				if (rptTravelerArr != null && !rptTravelerArr.isEmpty()) {
					pm51Mapper.deleteTripRptD02(delParam);
					for (Map<String, String> travelerMap : rptTravelerArr) {
						travelerMap.put("tripRptNo", tripRptNo);
						travelerMap.put("coCd", (String) paramMap.get("coCd"));
						pm51Mapper.insertTripRptD02(travelerMap);
					}
				}
			}
		}

		// 프로젝트 상세 (TB_PM52D03) 저장 (자금집행담당자 수정 지원, 전송된 경우)
		if (paramMap.containsKey("rptProjectArr")) {
			String rptProjectArrStr = (String) paramMap.get("rptProjectArr");
			if (hasText(rptProjectArrStr)) {
				List<Map<String, String>> rptProjectArr = gsonDtl.fromJson(rptProjectArrStr, dtlMap);
				if (rptProjectArr != null && !rptProjectArr.isEmpty()) {
					pm51Mapper.deleteTripRptD03(delParam);
					for (Map<String, String> projectMap : rptProjectArr) {
						projectMap.put("tripRptNo", tripRptNo);
						if (!hasText(projectMap.get("coCd"))) {
							projectMap.put("coCd", (String) paramMap.get("coCd"));
						}
						pm51Mapper.insertTripRptD03(projectMap);
					}
				}
			}
		}

		if (paramMap.containsKey("expenseDtlArr")) {
			String expenseDtlArrStr = (String) paramMap.get("expenseDtlArr");
			if (hasText(expenseDtlArrStr)) {
				List<Map<String, String>> expenseDtlArr = gsonDtl.fromJson(expenseDtlArrStr, dtlMap);
				if (expenseDtlArr != null && !expenseDtlArr.isEmpty()) {
					for (Map<String, String> expenseDtlMap : expenseDtlArr) {
						expenseDtlMap.put("tripRptNo", tripRptNo);
						expenseDtlMap.put("userId", userId);
						expenseDtlMap.put("pgmId", (String) paramMap.get("pgmId"));
						pm51Mapper.insertTripRptD01(expenseDtlMap);

						// 회계담당자 입력값을 원본 출장경비(TB_PM01D01)에도 동기화 (점유(TRIP_RPT_NO)는 지급완료 시점에만 처리)
						pm51Mapper.updateTripExpenseStatus(new HashMap<String, Object>(expenseDtlMap));
					}
				}
			}
		}

		// 카드사 명세 (요청에 전송된 경우에만 처리, "[]"는 전체 삭제)
		if (paramMap.get("rptCardArr") != null) {
			Map<String, String> cardDelParam = new HashMap<>();
			cardDelParam.put("tripRptNo", tripRptNo);
			cardDelParam.put("reqNo", tripRptNo);
			pm51Mapper.deleteTripRptD04(cardDelParam);

			List<Map<String, String>> rptCardArr = gsonDtl.fromJson((String) paramMap.get("rptCardArr"), dtlMap);
			if (rptCardArr != null && !rptCardArr.isEmpty()) {
				for (Map<String, String> cardMap : rptCardArr) {
					cardMap.put("tripRptNo", tripRptNo);
					cardMap.put("userId", userId);
					cardMap.put("pgmId", "PM5102P01");
					pm51Mapper.insertTripRptD04(cardMap);
				}
			}
		}

		// 일비정산 통화별 상세 (요청에 전송된 경우에만 처리, "[]"는 전체 삭제)
		if (paramMap.get("rptDailyArr") != null) {
			pm51Mapper.deleteTripRptD05(delParam);

			List<Map<String, String>> rptDailyArr = gsonDtl.fromJson((String) paramMap.get("rptDailyArr"), dtlMap);
			if (rptDailyArr != null && !rptDailyArr.isEmpty()) {
				for (Map<String, String> dailyMap : rptDailyArr) {
					dailyMap.put("tripRptNo", tripRptNo);
					dailyMap.put("creatId", userId);
					dailyMap.put("pgmId", "PM5102P01");
					pm51Mapper.insertTripRptD05(dailyMap);
				}
			}
		}

		// 실비정산 상세 (요청에 전송된 경우에만 처리, "[]"는 전체 삭제)
		if (paramMap.get("rptActualArr") != null) {
			pm51Mapper.deleteTripRptD06(delParam);

			List<Map<String, String>> rptActualArr = gsonDtl.fromJson((String) paramMap.get("rptActualArr"), dtlMap);
			if (rptActualArr != null && !rptActualArr.isEmpty()) {
				for (Map<String, String> actualMap : rptActualArr) {
					actualMap.put("tripRptNo", tripRptNo);
					actualMap.put("creatId", userId);
					actualMap.put("pgmId", "PM5102P01");
					pm51Mapper.insertTripRptD06(actualMap);
				}
			}
		}

		boolean isPayFlow = "Y".equals(paramMap.get("isPayFlow")) || "PAY".equals(paramMap.get("saveMode"));
		boolean isApproveFlow = "Y".equals(paramMap.get("isApproveFlow")) || "APPROVE".equals(paramMap.get("saveMode"));

		// 3. 결재 승인 처리 (isApproveFlow인 경우에만 수행)
		if (isApproveFlow) {
			Map<String, String> approveReq = new HashMap<>();
			approveReq.put("tripRptNo", tripRptNo);
			approveReq.put("userId", userId);
			approveReq.put("userNm", paramMap.get("userNm") != null ? String.valueOf(paramMap.get("userNm")) : null);
			approveReq.put("pgmId", paramMap.get("pgmId") != null ? String.valueOf(paramMap.get("pgmId")) : "PM5102P01");
			approveReq.put("apprOpinion", "회계정산 결재");
			approveTripRptApprovalLine(approveReq);
		}

		// 4. 지급완료 처리 (isPayFlow인 경우에만 수행)
		if (isPayFlow) {
			// 일반결재 완료 여부 검증 (DB 최신 상태 재조회)
			m02 = pm51Mapper.selectTripRptM01(m02Param);
			if (m02 == null) {
				throw new RuntimeException("출장복명서 정보를 찾을 수 없습니다.");
			}

			// 일반결재 완료 여부 검증 (TODODIV2200 신청부서 일반결재선 전원 승인 완료 여부 - PM5101 동일)
			validateTripRptGeneralApprovalDone(tripRptNo);
			if (hasText(m02.get("payDt"))) {
				throw new RuntimeException("이미 지급완료 처리된 출장복명서입니다.");
			}

			// 지급확정 전 점유 충돌 검사: 다른 복명서가 이미 점유한 경비가 있으면 전체 중단
			List<Map<String, String>> payTargetRows = new ArrayList<>();
			String payTargetArrStr = (String) paramMap.get("expenseDtlArr");
			if (hasText(payTargetArrStr)) {
				List<Map<String, String>> parsedRows = gsonDtl.fromJson(payTargetArrStr, dtlMap);
				if (parsedRows != null) {
					payTargetRows.addAll(parsedRows);
				}
			}
			if (!payTargetRows.isEmpty()) {
				Map<String, Object> occupiedParam = new HashMap<>();
				occupiedParam.put("tripRptNo", tripRptNo);
				occupiedParam.put("rows", payTargetRows);
				List<Map<String, Object>> occupiedList = pm51Mapper.selectTripExpenseOccupiedByOther(occupiedParam);
				if (occupiedList != null && !occupiedList.isEmpty()) {
					StringBuilder sb = new StringBuilder();
					sb.append("다른 복명서가 이미 점유한 출장경비가 ").append(occupiedList.size()).append("건 있어 지급확정을 중단했습니다.\n");
					int printed = 0;
					for (Map<String, Object> occupied : occupiedList) {
						if (printed >= 5) {
							sb.append("\n... 외 ").append(occupiedList.size() - printed).append("건");
							break;
						}
						sb.append("\n- ").append(occupied.get("workRptDt"))
							.append(" / 금액 ").append(occupied.get("tripRptAmt"))
							.append(" / 복명서 ").append(occupied.get("tripRptNo"));
						printed++;
					}
					sb.append("\n\n경비내역을 재조회한 뒤 다시 확인해 주세요.");
					throw new RuntimeException(sb.toString());
				}
			}

			// 자금담당자(SPECRTS15) 본인 결재처리 시점에만 복명서 지급완료 처리
			Map<String, String> payDoneParam = new HashMap<>();
			payDoneParam.put("tripRptNo", tripRptNo);
			payDoneParam.put("userId", userId);
			payDoneParam.put("pgmId", (String) paramMap.get("pgmId"));
			pm51Mapper.updateTripRptPayDone(payDoneParam);

			// 지급완료 시점에만 출장경비(TB_PM01D01) 점유
			Map<String, String> payClearParam = new HashMap<>();
			payClearParam.put("tripRptNo", tripRptNo);
			payClearParam.put("userId", userId);
			payClearParam.put("pgmId", (String) paramMap.get("pgmId"));
			pm51Mapper.updateTripExpenseStatusClearForPay(payClearParam);

			for (Map<String, String> payRow : payTargetRows) {
				payRow.put("tripRptNo", tripRptNo);
				payRow.put("userId", userId);
				payRow.put("pgmId", (String) paramMap.get("pgmId"));
				pm51Mapper.updateTripExpenseStatusLinkForPay(payRow);
			}
		}

		return result;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Map<String, Object> approveTripRptApprovalLine(Map<String, String> paramMap) throws Exception {
		String tripRptNo = paramMap.get("tripRptNo");
		String userId = paramMap.get("userId");
		String pgmId = paramMap.get("pgmId") != null ? paramMap.get("pgmId") : "PM5102P01";

		Map<String, Object> returnMap = new HashMap<>();

		// AM 전자결재 연동 문서(PM52)가 존재하는 경우 AM 승인을 우선 호출하여 WB20 결재선과 함께 자동 승인 연계한다.
		Map<String, String> settleDocParam = new HashMap<>();
		settleDocParam.put("tripReqNo", tripRptNo);
		Map<String, String> settleAmDoc = pm51Mapper.selectAmDocInfoByTripReqNo(settleDocParam);

		boolean settleAmApproved = false;
		if (settleAmDoc != null && hasText(settleAmDoc.get("docId"))) {
			Map<String, Object> approvalParam = new HashMap<>();
			approvalParam.put("docId", settleAmDoc.get("docId"));
			approvalParam.put("coCd", settleAmDoc.get("coCd"));
			approvalParam.put("userId", userId);
			String approverNm = paramMap.get("userNm");
			if (!hasText(approverNm)) {
				Map<String, String> uParam = new HashMap<>();
				uParam.put("userId", userId);
				Map<String, String> uInfo = cm06Mapper.selectUserInfo(uParam);
				if (uInfo != null) {
					approverNm = uInfo.get("name");
				}
			}
			approvalParam.put("userNm", approverNm);
			approvalParam.put("pgmId", pgmId);
			approvalParam.put("apprOpinion", paramMap.get("apprOpinion") != null ? paramMap.get("apprOpinion") : "승인");
			Map<String, Object> amRes = am11Svc.approveDocument(approvalParam);
			if (amRes != null && "200".equals(String.valueOf(amRes.get("resultCode")))) {
				settleAmApproved = true;
				returnMap.put("resultCode", 200);
				returnMap.put("resultMessage", "결재 승인되었습니다.");
				returnMap.put("result", amRes);
				return returnMap;
			} else {
				throw new RuntimeException(amRes != null ? String.valueOf(amRes.get("resultMessage")) : "전자결재 승인 처리에 실패했습니다.");
			}
		}

		if (!settleAmApproved) {
			String todoDiv2CodeId = paramMap.get("todoDiv2CodeId");
			if (!hasText(todoDiv2CodeId)) {
				todoDiv2CodeId = "TODODIV2201";
			}
			Map<String, String> approvalLineParam = new HashMap<>();
			approvalLineParam.put("todoNo", tripRptNo);
			approvalLineParam.put("todoDiv2CodeId", todoDiv2CodeId);
			List<Map<String, String>> approvalLines = wb20Svc.selectGetApprovalList(approvalLineParam);
			boolean approved = false;
			if (approvalLines != null) {
				for (Map<String, String> line : approvalLines) {
					if (userId.equals(line.get("todoId")) && !"Y".equals(line.get("sanctnSttus"))) {
						Map<String, String> approveParam = new HashMap<>(line);
						approveParam.put("todoCfOpn", paramMap.get("apprOpinion") != null ? paramMap.get("apprOpinion") : "");
						approveParam.put("userId", userId);
						approveParam.put("pgmId", pgmId);
						Map<String, String> wb20Res = wb20Svc.insertApprovalLine(approveParam);
						approved = true;
						returnMap.put("resultCode", 200);
						returnMap.put("resultMessage", "결재 승인되었습니다.");
						returnMap.put("result", wb20Res);
						break;
					}
				}
			}
			if (!approved) {
				throw new RuntimeException("결재할 차례가 아니거나 이미 결재하셨습니다.");
			}
		}
		return returnMap;
	}

	@Override
	public int updateTripRptPayCancel(Map<String, String> paramMap) throws Exception {
		String tripRptNo = paramMap.get("tripRptNo");
		String userId = paramMap.get("userId");

		Map<String, String> m02Param = new HashMap<>();
		m02Param.put("tripRptNo", tripRptNo);
		Map<String, String> m02 = pm51Mapper.selectTripRptM01(m02Param);
		if (m02 == null) {
			throw new RuntimeException("출장복명서 정보를 찾을 수 없습니다.");
		}
		if (!hasText(m02.get("payDt"))) {
			throw new RuntimeException("지급완료 처리된 출장복명서가 아닙니다.");
		}

		// 회계담당자(SPECRTS15) 권한 검증 (updateTripRptAcctSettle과 동일 패턴 - selectAcctMngApproverIds() 재사용)
		String[] acctApprovers = selectAcctMngApproverIds();
		boolean isAcctUser = false;
		for (String approverId : acctApprovers) {
			if (hasText(approverId) && approverId.trim().equals(userId)) {
				isAcctUser = true;
				break;
			}
		}
		if (!isAcctUser) {
			throw new RuntimeException("회계담당자만 지급완료를 취소할 수 있습니다.");
		}

		// 지급취소는 지급만 취소하고 관리부서 결재선은 유지한다(신청서 updateTripReqPayCancel과 동일 정책).
		// 기존에는 지불담당자(PAY_ID) 본인의 관리결재행을 결재전 상태로 환원했으나, 결재와 지급 기능 분리에 따라 제거함.
		// Map<String, String> approvalCancelParam = new HashMap<>();
		// approvalCancelParam.put("tripRptNo", tripRptNo);
		// approvalCancelParam.put("payId", m02.get("payId"));
		// approvalCancelParam.put("userId", userId);
		// approvalCancelParam.put("pgmId", paramMap.get("pgmId"));
		// pm51Mapper.updateTripRptPayCancelApproval(approvalCancelParam);

		// TB_PM52D01 백업 데이터 삭제 (지급완료 취소이므로 스냅샷 제거)
		Map<String, String> d03DeleteParam = new HashMap<>();
		d03DeleteParam.put("tripRptNo", tripRptNo);
		pm51Mapper.deleteTripRptD01(d03DeleteParam);

		// TB_PM01D01 지급 관련 필드 초기화 (복명서번호/회계등록/지급회차/예비구분/카드환율)
		Map<String, String> clearParam = new HashMap<>();
		clearParam.put("tripRptNo", tripRptNo);
		clearParam.put("userId", userId);
		clearParam.put("pgmId", paramMap.get("pgmId"));
		pm51Mapper.clearTripExpenseStatusByRptNo(clearParam);

		Map<String, String> cancelParam = new HashMap<>();
		cancelParam.put("tripRptNo", tripRptNo);
		cancelParam.put("userId", userId);
		cancelParam.put("pgmId", paramMap.get("pgmId"));
		return pm51Mapper.updateTripRptPayCancel(cancelParam);
	}

	@Override
	public List<Map<String, String>> selectTrnContractList(Map<String, String> paramMap) {
		return pm51Mapper.selectTrnContractList(paramMap);
	}

	// =========================================================================
	// 항공권 신청·발권 및 비용관리 (PM5104: TB_PM51A01 / A02 / A03)
	// =========================================================================

	// 항공권 발권 담당자 고정 ID 목록 (공통코드 CODE_ID='SPECRTS21'의 CODE_ETC, 콤마 구분)
	private String[] selectAirTicketHandlerIds() {
		Map<String, String> codeMap = new HashMap<>();
		codeMap.put("codeId", "SPECRTS21");
		Map<String, String> codeDetail = cm05Svc.selectCodeInfo(codeMap);
		if (codeDetail == null) {
			return new String[0];
		}
		String codeEtc = codeDetail.get("codeEtc");
		if (!hasText(codeEtc) || "null".equalsIgnoreCase(codeEtc.trim())) {
			return new String[0];
		}
		return codeEtc.split(",");
	}

	private boolean isAirTicketHandler(String loginUserId) {
		if (!hasText(loginUserId)) return false;
		for (String handlerId : selectAirTicketHandlerIds()) {
			if (handlerId != null && loginUserId.trim().equalsIgnoreCase(handlerId.trim())) {
				return true;
			}
		}
		return false;
	}

	// 항공권 발권/비용 관리 권한: SPECRTS21(항공권 담당자) 또는 SPECRTS15(회계 자금담당자)
	private boolean canManageAirTicketIssue(String loginUserId) {
		return isAirTicketHandler(loginUserId) || isAcctMngApprover(loginUserId);
	}

	private String normalizeDigits(String val, int maxLen) {
		if (!hasText(val)) return "";
		String digits = val.replaceAll("[^0-9]", "");
		return digits.length() > maxLen ? digits.substring(0, maxLen) : digits;
	}

	@Override
	public int selectAirTicketListCount(Map<String, String> paramMap) {
		return pm51Mapper.selectAirTicketListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectAirTicketList(Map<String, String> paramMap) {
		return pm51Mapper.selectAirTicketList(paramMap);
	}

	@Override
	public List<Map<String, String>> selectAirTicketListByTripReq(Map<String, String> paramMap) {
		if (!hasText(paramMap.get("tripReqNo"))) {
			return Collections.emptyList();
		}
		return pm51Mapper.selectAirTicketListByTripReq(paramMap);
	}

	@Override
	public Map<String, Object> selectAirTicketDtl(Map<String, String> paramMap) {
		Map<String, Object> result = new HashMap<>();
		String airReqNo = paramMap.get("airReqNo");
		String tripReqNo = paramMap.get("tripReqNo");

		if (hasText(airReqNo)) {
			Map<String, String> a01 = pm51Mapper.selectAirTicketA01(paramMap);
			if (a01 == null) {
				throw new RuntimeException("항공권 신청 정보를 찾을 수 없습니다.");
			}
			result.put("a01", a01);
			result.put("a02", pm51Mapper.selectAirTicketA02(paramMap));
			result.put("a03", pm51Mapper.selectAirTicketA03(paramMap));
			if (!hasText(tripReqNo)) {
				tripReqNo = a01.get("tripReqNo");
			}
		}

		if (hasText(tripReqNo)) {
			Map<String, String> reqParam = new HashMap<>();
			reqParam.put("tripReqNo", tripReqNo);
			result.put("tripM01", pm51Mapper.selectTripReqM01(reqParam));
			result.put("tripD01", pm51Mapper.selectTripReqD01(reqParam));
			result.put("tripD03", pm51Mapper.selectTripReqD03(reqParam));
		}

		String loginUserId = paramMap.get("userId");
		boolean canManage = canManageAirTicketIssue(loginUserId);
		result.put("isAirHandler", isAirTicketHandler(loginUserId));
		result.put("isAcctUser", isAcctMngApprover(loginUserId));
		result.put("canManageIssue", canManage);
		result.put("defaultHandlerIds", selectAirTicketHandlerIds());
		try {
			List<Map<String, String>> rawPvList = pm51Mapper.selectPassportVisaList(new HashMap<String, String>());
			if (canManage) {
				result.put("passportVisaList", rawPvList);
			} else {
				// 일반 사용자에게는 여권번호·비고 등 개인정보를 제외하고 크로스체크 배지 판정용 최소 필드만 제공
				List<Map<String, String>> maskedList = new ArrayList<>();
				if (rawPvList != null) {
					for (Map<String, String> pv : rawPvList) {
						if (pv == null) continue;
						Map<String, String> m = new HashMap<>();
						m.put("userId", pv.get("userId"));
						m.put("userNm", pv.get("userNm"));
						m.put("deptNm", pv.get("deptNm"));
						m.put("compNm", pv.get("compNm"));
						m.put("passportExpDt", pv.get("passportExpDt"));
						m.put("usEstaExpDt", pv.get("usEstaExpDt"));
						m.put("usB1b2ExpDt", pv.get("usB1b2ExpDt"));
						m.put("cnVisaExpDt", pv.get("cnVisaExpDt"));
						m.put("inVisaExpDt", pv.get("inVisaExpDt"));
						m.put("trVisaExpDt", pv.get("trVisaExpDt"));
						maskedList.add(m);
					}
				}
				result.put("passportVisaList", maskedList);
			}
		} catch (Exception e) {
			logger.warn("항공권 상세 연계 여권/비자 조회 생략(TB_PM51P01 미생성 등): {}", e.getMessage());
			result.put("passportVisaList", Collections.emptyList());
		}
		return result;
	}

	@Override
	public String selectNextAirIssueNo(Map<String, String> paramMap) {
		String issueYm = normalizeDigits(paramMap.get("issueYm"), 6);
		if (issueYm.length() < 6) {
			String issueDt = normalizeDigits(paramMap.get("issueDt"), 8);
			if (issueDt.length() >= 6) {
				issueYm = issueDt.substring(0, 6);
			} else {
				issueYm = new java.text.SimpleDateFormat("yyyyMM").format(new java.util.Date());
			}
		}
		Map<String, String> qParam = new HashMap<>();
		qParam.put("issueYm", issueYm);
		return pm51Mapper.selectNextAirIssueNo(qParam);
	}

	@Override
	public Map<String, Object> saveAirTicketReq(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		String tripReqNo = hasText(paramMap.get("tripReqNo")) ? paramMap.get("tripReqNo").trim() : "";
		Map<String, String> tripM01 = null;
		if (hasText(tripReqNo)) {
			// Final Pre-Check: 원천 출장신청서 존재 확인 (결재 진행 전/중/후 모두 항공권 신청 허용)
			Map<String, String> reqCheckParam = new HashMap<>();
			reqCheckParam.put("tripReqNo", tripReqNo);
			tripM01 = pm51Mapper.selectTripReqM01(reqCheckParam);
			if (tripM01 == null) {
				throw new RuntimeException("원천 출장신청서 정보를 찾을 수 없습니다.");
			}
			paramMap.put("tripReqNo", tripReqNo);
		} else {
			// 출장신청서 미연계 단독 항공권 신청
			paramMap.put("tripReqNo", null);
		}

		String airReqNo = paramMap.get("airReqNo");
		String loginUserId = hasText(paramMap.get("userId")) ? paramMap.get("userId").trim() : "";
		if (!hasText(loginUserId)) {
			throw new RuntimeException("사용자 정보가 없습니다.");
		}
		String pgmId = hasText(paramMap.get("pgmId")) ? paramMap.get("pgmId").trim() : "PM5104P01";
		paramMap.put("pgmId", pgmId);
		if (!hasText(paramMap.get("coCd"))) {
			paramMap.put("coCd", (tripM01 != null && hasText(tripM01.get("coCd"))) ? tripM01.get("coCd") : "GUN");
		}
		if (!hasText(paramMap.get("reqUserId"))) {
			paramMap.put("reqUserId", loginUserId);
		}
		if (!hasText(paramMap.get("handlerId"))) {
			String[] handlers = selectAirTicketHandlerIds();
			if (handlers.length > 0 && hasText(handlers[0])) {
				paramMap.put("handlerId", handlers[0].trim());
			}
		}

		boolean isNew = !hasText(airReqNo);
		if (!isNew) {
			// Final Pre-Check: 실시간 DB 상태 재조회
			Map<String, String> existing = pm51Mapper.selectAirTicketA01(paramMap);
			if (existing == null) {
				throw new RuntimeException("수정 대상 항공권 신청 정보를 찾을 수 없습니다.");
			}
			String curSts = existing.get("reqStsCd");
			if ("AIRSTS03".equals(curSts)) {
				throw new RuntimeException("이미 발권완료된 항공권 신청정보는 수정할 수 없습니다. 변경이 필요하면 신규 추가요청해 주세요.");
			}
			if ("AIRSTS09".equals(curSts)) {
				throw new RuntimeException("취소된 항공권 신청정보는 수정할 수 없습니다.");
			}
			List<Map<String, String>> existingCosts = pm51Mapper.selectAirTicketA03(paramMap);
			boolean hasIssueInfo = "AIRSTS02".equals(curSts)
					|| hasText(existing.get("issueNo"))
					|| (existingCosts != null && !existingCosts.isEmpty());
			if (hasIssueInfo && !canManageAirTicketIssue(loginUserId)) {
				throw new RuntimeException("발권 정보가 입력된 이후에는 항공권 담당자만 처리할 수 있습니다.");
			}
			pm51Mapper.updateAirTicketA01(paramMap);
		} else {
			paramMap.put("reqStsCd", "AIRSTS01");
			pm51Mapper.insertAirTicketA01(paramMap);
			airReqNo = paramMap.get("airReqNo");
		}

		// 탑승자 및 출발/복귀 구간 저장 (TB_PM51A02)
		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		Type mapListType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		List<Map<String, String>> paxList = hasText(paramMap.get("paxArr"))
				? gson.fromJson(paramMap.get("paxArr"), mapListType)
				: Collections.emptyList();
		if (paxList == null || paxList.isEmpty()) {
			throw new RuntimeException("항공권 탑승자를 1명 이상 선택해 주세요.");
		}

		Map<String, String> delParam = new HashMap<>();
		delParam.put("airReqNo", airReqNo);
		pm51Mapper.deleteAirTicketA02(delParam);

		int seq = 1;
		for (Map<String, String> pax : paxList) {
			if (pax == null || !hasText(pax.get("userNm"))) continue;
			Map<String, String> row = new HashMap<>(pax);
			row.put("airReqNo", airReqNo);
			row.put("paxSeq", String.valueOf(seq++));
			row.put("outDepDtm", normalizeDigits(row.get("outDepDtm"), 12));
			row.put("outArrDtm", normalizeDigits(row.get("outArrDtm"), 12));
			row.put("inDepDtm", normalizeDigits(row.get("inDepDtm"), 12));
			row.put("inArrDtm", normalizeDigits(row.get("inArrDtm"), 12));
			pm51Mapper.insertAirTicketA02(row);
		}
		if (seq == 1) {
			throw new RuntimeException("유효한 탑승자 정보가 없습니다.");
		}

		// 외주작업계획(TB_PM60M02) ↔ 항공권 신청번호 자동 연계 (단일 트랜잭션 내 처리)
		autoLinkPm60VndrAirReqNo(airReqNo, tripReqNo, paramMap, paxList, pgmId);

		String fileTrgtKey = hasText(paramMap.get("fileTrgtKey")) ? paramMap.get("fileTrgtKey") : airReqNo;
		uploadTripFiles(paramMap, mRequest, fileTrgtKey, pgmId);

		Map<String, Object> result = new HashMap<>();
		result.put("coCd", hasText(paramMap.get("coCd")) ? paramMap.get("coCd") : "GUN");
		result.put("airReqNo", airReqNo);
		result.put("tripReqNo", tripReqNo);
		result.put("reqStsCd", "AIRSTS01");
		result.put("notifyType", isNew || "Y".equals(paramMap.get("sendAlertYn")) ? "REQ" : "NONE");
		result.put("handlerId", paramMap.get("handlerId"));
		result.put("reqUserId", paramMap.get("reqUserId"));
		result.put("reqTitle", hasText(paramMap.get("tripPurpose")) ? paramMap.get("tripPurpose") : paramMap.get("reqTitle"));
		result.put("salesCds", hasText(paramMap.get("salesCds")) ? paramMap.get("salesCds") : paramMap.get("repSalesCd"));
		result.put("paxCount", seq - 1);
		return result;
	}

	@Override
	public Map<String, Object> saveAirTicketIssue(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		String airReqNo = paramMap.get("airReqNo");
		if (!hasText(airReqNo)) {
			throw new RuntimeException("항공권 신청번호가 없습니다.");
		}
		String loginUserId = hasText(paramMap.get("userId")) ? paramMap.get("userId").trim() : "";
		if (!canManageAirTicketIssue(loginUserId)) {
			throw new RuntimeException("항공권 발권·비용 관리는 지정 담당자(SPECRTS21) 또는 회계 자금담당자(SPECRTS15)만 처리할 수 있습니다.");
		}

		// Final Pre-Check: 실시간 DB 상태 재조회
		Map<String, String> existing = pm51Mapper.selectAirTicketA01(paramMap);
		if (existing == null) {
			throw new RuntimeException("항공권 신청 정보를 찾을 수 없습니다.");
		}
		String prevSts = existing.get("reqStsCd");
		String targetSts = hasText(paramMap.get("reqStsCd")) ? paramMap.get("reqStsCd").trim() : "AIRSTS02";
		if ("AIRSTS09".equals(prevSts)) {
			if (!"AIRSTS03".equals(targetSts)) {
				// 취소 상태의 일반 임시저장(취소비용 저장)은 상태 AIRSTS09 유지
				targetSts = "AIRSTS09";
			}
			// AIRSTS03 요청 시에는 재발행 완료(발권완료 전환)로 처리 (아래 재발행 비용행 검증 수행)
		}
		String pgmId = hasText(paramMap.get("pgmId")) ? paramMap.get("pgmId").trim() : "PM5104P01";
		paramMap.put("pgmId", pgmId);

		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		Type mapListType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		List<Map<String, String>> paxList = hasText(paramMap.get("paxArr"))
				? gson.fromJson(paramMap.get("paxArr"), mapListType)
				: Collections.emptyList();
		List<Map<String, String>> costList = hasText(paramMap.get("costArr"))
				? gson.fromJson(paramMap.get("costArr"), mapListType)
				: Collections.emptyList();

		if (paxList == null || paxList.isEmpty()) {
			throw new RuntimeException("탑승자 일정 정보가 없습니다.");
		}

		// 발권완료(AIRSTS03) 시 출발 일정 및 발권/항공료 내역 필수 검증
		if ("AIRSTS03".equals(targetSts)) {
			for (Map<String, String> pax : paxList) {
				if (pax == null || !hasText(pax.get("userNm"))) continue;
				if (!hasText(pax.get("outItineraryTxt")) && !hasText(pax.get("outDepDtm"))) {
					throw new RuntimeException("[" + pax.get("userNm") + "] 출발 일정(출발일자)을 반드시 기록해 주세요.");
				}
			}
			if (costList == null || costList.isEmpty()) {
				throw new RuntimeException("발권완료 처리 시 발권/항공료 내역을 1건 이상 입력해 주세요.");
			}
		}

		// 관리번호(YYYYMM-NN) 자동채번 (미입력 시 발행일 기준 자동생성, 동일 발권 묶음 공유)
		String issueNo = hasText(paramMap.get("issueNo")) ? paramMap.get("issueNo").trim() : existing.get("issueNo");
		if (!hasText(issueNo)) {
			String firstIssueDt = "";
			if (costList != null && !costList.isEmpty() && costList.get(0) != null) {
				firstIssueDt = costList.get(0).get("issueDt");
			}
			Map<String, String> seqParam = new HashMap<>();
			seqParam.put("issueDt", firstIssueDt);
			issueNo = selectNextAirIssueNo(seqParam);
		}
		paramMap.put("issueNo", issueNo);
		paramMap.put("reqStsCd", targetSts);

		pm51Mapper.updateAirTicketA01Issue(paramMap);

		// 탑승자 일정 갱신 (TB_PM51A02)
		// - 취소(AIRSTS09) 제외 + 탑승자/비고/일정 변경 시에만 갱신 (미변경 시 기존 데이터 보존)
		boolean paxChanged = !hasText(paramMap.get("paxChangedYn")) || "Y".equalsIgnoreCase(paramMap.get("paxChangedYn"));
		boolean costChanged = !hasText(paramMap.get("costChangedYn")) || "Y".equalsIgnoreCase(paramMap.get("costChangedYn"));
		Map<String, String> delParam = new HashMap<>();
		delParam.put("airReqNo", airReqNo);
		if (!"AIRSTS09".equals(prevSts) && paxChanged) {
			pm51Mapper.deleteAirTicketA02(delParam);

			int pSeq = 1;
			for (Map<String, String> pax : paxList) {
				if (pax == null || !hasText(pax.get("userNm"))) continue;
				Map<String, String> row = new HashMap<>(pax);
				row.put("airReqNo", airReqNo);
				if (!hasText(row.get("paxSeq"))) {
					row.put("paxSeq", String.valueOf(pSeq));
				}
				pSeq++;
				row.put("outDepDtm", normalizeDigits(row.get("outDepDtm"), 12));
				row.put("outArrDtm", normalizeDigits(row.get("outArrDtm"), 12));
				row.put("inDepDtm", normalizeDigits(row.get("inDepDtm"), 12));
				row.put("inArrDtm", normalizeDigits(row.get("inArrDtm"), 12));
				pm51Mapper.insertAirTicketA02(row);
			}
		}

		// 비용/정산 상세 갱신 (TB_PM51A03) — 비용 변경 시에만 갱신
		if (costChanged) {
			pm51Mapper.deleteAirTicketA03(delParam);
			int cSeq = 1;
			String todayYmd = new java.text.SimpleDateFormat("yyyyMMdd").format(new java.util.Date());
			if (costList != null) {
				for (Map<String, String> cost : costList) {
					if (cost == null) continue;
					Map<String, String> cRow = new HashMap<>(cost);
					cRow.put("airReqNo", airReqNo);
					cRow.put("costSeq", String.valueOf(cSeq++));
					if (!hasText(cRow.get("paxSeq"))) cRow.put("paxSeq", "1");
					if (!hasText(cRow.get("issueNo"))) cRow.put("issueNo", issueNo);
					String iDt = normalizeDigits(cRow.get("issueDt"), 8);
					cRow.put("issueDt", hasText(iDt) ? iDt : todayYmd);
					cRow.put("ticketNo", hasText(cRow.get("ticketNo")) ? cRow.get("ticketNo").trim() : "");
					cRow.put("airlineCd", hasText(cRow.get("airlineCd")) ? cRow.get("airlineCd").trim() : "");
					if (!hasText(cRow.get("costDiv"))) cRow.put("costDiv", "AIRCOST01");
					cRow.put("amt", String.valueOf(parseDoubleSafe(cRow.get("amt"))));
					cRow.put("feeAmt", String.valueOf(parseDoubleSafe(cRow.get("feeAmt"))));
					cRow.put("ktxAmt", String.valueOf(parseDoubleSafe(cRow.get("ktxAmt"))));
					cRow.put("insAmt", String.valueOf(parseDoubleSafe(cRow.get("insAmt"))));
					cRow.put("visaAmt", String.valueOf(parseDoubleSafe(cRow.get("visaAmt"))));
					cRow.put("hotelAmt", String.valueOf(parseDoubleSafe(cRow.get("hotelAmt"))));
					cRow.put("noshowFeeAmt", String.valueOf(parseDoubleSafe(cRow.get("noshowFeeAmt"))));
					cRow.put("ticketAmt", String.valueOf(parseDoubleSafe(cRow.get("ticketAmt"))));
					cRow.put("refundFeeAmt", String.valueOf(parseDoubleSafe(cRow.get("refundFeeAmt"))));
					cRow.put("userId", loginUserId);
					pm51Mapper.insertAirTicketA03(cRow);
				}
			}
		}

		String fileTrgtKey = hasText(existing.get("fileTrgtKey")) ? existing.get("fileTrgtKey") : airReqNo;
		String rawDelFiles = paramMap.get("deleteFileArr");
		if ("AIRSTS03".equals(prevSts) && hasText(rawDelFiles) && !"[]".equals(rawDelFiles.trim())) {
			throw new RuntimeException("발권완료된 항공권 신청의 기존 첨부파일은 삭제할 수 없습니다.");
		}
		uploadTripFiles(paramMap, mRequest, fileTrgtKey, pgmId);

		Map<String, Object> result = new HashMap<>();
		result.put("coCd", hasText(existing.get("coCd")) ? existing.get("coCd") : (hasText(paramMap.get("coCd")) ? paramMap.get("coCd") : "GUN"));
		result.put("airReqNo", airReqNo);
		result.put("tripReqNo", hasText(existing.get("tripReqNo")) ? existing.get("tripReqNo") : "");
		result.put("issueNo", issueNo);
		result.put("reqStsCd", targetSts);
		String sendAlertYn = hasText(paramMap.get("sendAlertYn")) ? paramMap.get("sendAlertYn").trim() : "";
		boolean shouldSendAlert = "AIRSTS03".equals(targetSts)
				&& ("Y".equalsIgnoreCase(sendAlertYn)
					|| (!hasText(sendAlertYn) && !"AIRSTS03".equals(prevSts)));
		result.put("notifyType", shouldSendAlert ? "ISSUE_DONE" : "NONE");
		result.put("reqUserId", hasText(existing.get("reqUserId")) ? existing.get("reqUserId") : existing.get("creatId"));
		result.put("handlerId", loginUserId);
		result.put("reqTitle", hasText(existing.get("tripPurpose")) ? existing.get("tripPurpose") : existing.get("reqTitle"));
		return result;
	}

	@Override
	public Map<String, Object> cancelAirTicketReq(Map<String, String> paramMap) throws Exception {
		String airReqNo = paramMap.get("airReqNo");
		String loginUserId = paramMap.get("userId");
		if (!hasText(airReqNo)) {
			throw new RuntimeException("취소할 항공권 신청번호가 없습니다.");
		}
		String cancelRsn = hasText(paramMap.get("cancelRsn")) ? paramMap.get("cancelRsn").trim() : "";
		if (!hasText(cancelRsn)) {
			throw new RuntimeException("취소 사유를 입력해 주세요.");
		}
		// Final Pre-Check
		Map<String, String> existing = pm51Mapper.selectAirTicketA01(paramMap);
		if (existing == null) {
			throw new RuntimeException("항공권 신청 정보를 찾을 수 없습니다.");
		}
		String curSts = existing.get("reqStsCd");
		if ("AIRSTS09".equals(curSts)) {
			throw new RuntimeException("이미 취소된 항공권 신청입니다.");
		}
		List<Map<String, String>> existingCosts = pm51Mapper.selectAirTicketA03(paramMap);
		boolean hasIssueInfo = "AIRSTS02".equals(curSts)
				|| "AIRSTS03".equals(curSts)
				|| hasText(existing.get("issueNo"))
				|| (existingCosts != null && !existingCosts.isEmpty());
		if (hasIssueInfo && !canManageAirTicketIssue(loginUserId)) {
			throw new RuntimeException("발권 정보가 입력된 항공권 신청은 항공권 담당자(SPECRTS21) 또는 회계 담당자만 취소할 수 있습니다.");
		}

		// 취소 대상자 목록 정리 (누락 시 탑승자 전체 자동 보강)
		String cancelPaxNms = hasText(paramMap.get("cancelPaxNms")) ? paramMap.get("cancelPaxNms").trim() : "";
		String cancelPaxSeqsRaw = hasText(paramMap.get("cancelPaxSeqs")) ? paramMap.get("cancelPaxSeqs").trim() : "";
		Set<String> cancelPaxSeqSet = new HashSet<>();
		if (hasText(cancelPaxSeqsRaw)) {
			for (String s : cancelPaxSeqsRaw.split(",")) {
				if (hasText(s)) cancelPaxSeqSet.add(s.trim());
			}
		}
		List<Map<String, String>> paxList = pm51Mapper.selectAirTicketA02(paramMap);
		if (!hasText(cancelPaxNms) && paxList != null && !paxList.isEmpty()) {
			StringBuilder sb = new StringBuilder();
			for (Map<String, String> p : paxList) {
				String pSeq = String.valueOf(p.getOrDefault("paxSeq", "")).trim();
				if (!cancelPaxSeqSet.isEmpty() && !cancelPaxSeqSet.contains(pSeq)) continue;
				String nm = p.get("userNm");
				if (hasText(nm)) {
					if (sb.length() > 0) sb.append(", ");
					sb.append(nm.trim());
				}
			}
			cancelPaxNms = sb.toString();
		}

		boolean isPartial = "Y".equalsIgnoreCase(paramMap.get("partialCancelYn"));
		// 부분취소 시 기존 취소대상자 이력이 있으면 병합 보관
		String prevCancelPax = existing.get("cancelPaxNms");
		String mergedCancelPax = cancelPaxNms;
		if (isPartial && hasText(prevCancelPax) && hasText(cancelPaxNms) && !prevCancelPax.contains(cancelPaxNms)) {
			mergedCancelPax = prevCancelPax + ", " + cancelPaxNms;
		}

		Map<String, String> cancelParam = new HashMap<>(paramMap);
		cancelParam.put("cancelRsn", cancelRsn);
		cancelParam.put("cancelPaxNms", mergedCancelPax);
		cancelParam.put("partialCancelYn", isPartial ? "Y" : "N");
		int updated = pm51Mapper.updateAirTicketA01Cancel(cancelParam);

		// 발권일과 취소일이 다를 수 있으므로, 별도 취소일자(cancelDt)의 신규 행으로 마이너스(-) 상계행 자동 추가
		int offsetCount = 0;
		boolean autoOffset = "Y".equalsIgnoreCase(paramMap.get("autoOffsetYn"));
		if (updated > 0 && autoOffset && existingCosts != null && !existingCosts.isEmpty()) {
			String todayYmd = new java.text.SimpleDateFormat("yyyyMMdd").format(new java.util.Date());
			String cancelDt = normalizeDigits(paramMap.get("cancelDt"), 8);
			if (!hasText(cancelDt)) cancelDt = todayYmd;

			int maxSeq = 0;
			for (Map<String, String> c : existingCosts) {
				int cs = (int) parseDoubleSafe(c.get("costSeq"));
				if (cs > maxSeq) maxSeq = cs;
			}
			for (Map<String, String> c : existingCosts) {
				if (c == null) continue;
				if ("CANCEL".equalsIgnoreCase(c.get("ticketDiv"))) continue;
				String pSeq = String.valueOf(c.getOrDefault("paxSeq", "")).trim();
				if (!cancelPaxSeqSet.isEmpty() && !cancelPaxSeqSet.contains(pSeq)) continue;
				double origAmt = parseDoubleSafe(c.get("amt"));
				double origTicketAmt = parseDoubleSafe(c.get("ticketAmt"));
				if (origAmt <= 0 && origTicketAmt <= 0) continue;

				Map<String, String> offRow = new HashMap<>();
				offRow.put("airReqNo", airReqNo);
				offRow.put("costSeq", String.valueOf(++maxSeq));
				offRow.put("paxSeq", hasText(pSeq) ? pSeq : "1");
				offRow.put("issueNo", hasText(c.get("issueNo")) ? c.get("issueNo") : existing.get("issueNo"));
				offRow.put("issueDt", cancelDt);
				offRow.put("ticketNo", hasText(c.get("ticketNo")) ? c.get("ticketNo") : "");
				offRow.put("airlineCd", hasText(c.get("airlineCd")) ? c.get("airlineCd") : "");
				offRow.put("costDiv", "AIRCOST04");
				offRow.put("amt", String.valueOf(origAmt > 0 ? -origAmt : 0.0));
				offRow.put("feeAmt", "0");
				offRow.put("ktxAmt", "0");
				offRow.put("insAmt", "0");
				offRow.put("visaAmt", "0");
				offRow.put("hotelAmt", "0");
				offRow.put("noshowFeeAmt", "0");
				offRow.put("ticketAmt", String.valueOf(origTicketAmt > 0 ? -origTicketAmt : 0.0));
				offRow.put("refundFeeAmt", "0");
				offRow.put("currCd", hasText(c.get("currCd")) ? c.get("currCd") : "CURR01");
				offRow.put("payMethod", hasText(c.get("payMethod")) ? c.get("payMethod") : "AIRPAY01");
				offRow.put("ticketDiv", "CANCEL");
				offRow.put("costType", hasText(c.get("costType")) ? c.get("costType") : "MFG");
				offRow.put("acctSubjCd", c.get("acctSubjCd"));
				offRow.put("tripDir", hasText(c.get("tripDir")) ? c.get("tripDir") : "RT");
				offRow.put("rmk", "[취소상계] " + cancelRsn);
				offRow.put("userId", loginUserId);
				pm51Mapper.insertAirTicketA03(offRow);
				offsetCount++;
			}
		}

		Map<String, Object> result = new HashMap<>();
		result.put("updated", updated);
		result.put("offsetCount", offsetCount);
		result.put("coCd", hasText(existing.get("coCd")) ? existing.get("coCd") : "GUN");
		result.put("airReqNo", airReqNo);
		result.put("tripReqNo", hasText(existing.get("tripReqNo")) ? existing.get("tripReqNo") : "");
		result.put("issueNo", existing.get("issueNo"));
		result.put("reqTitle", hasText(existing.get("tripPurpose")) ? existing.get("tripPurpose") : existing.get("reqTitle"));
		result.put("reqUserId", hasText(existing.get("reqUserId")) ? existing.get("reqUserId") : existing.get("creatId"));
		result.put("handlerId", existing.get("handlerId"));
		result.put("actorId", loginUserId);
		result.put("cancelRsn", cancelRsn);
		result.put("cancelPaxNms", cancelPaxNms);
		result.put("partialCancelYn", isPartial ? "Y" : "N");
		result.put("notifyType", updated > 0 ? "CANCEL" : "NONE");
		return result;
	}

	@Override
	public int deleteAirTicketReq(Map<String, String> paramMap) throws Exception {
		String airReqNo = paramMap.get("airReqNo");
		String loginUserId = paramMap.get("userId");
		if (!hasText(airReqNo)) {
			throw new RuntimeException("삭제할 항공권 신청번호가 없습니다.");
		}
		// DB 변경 직전 Final Pre-Check
		Map<String, String> existing = pm51Mapper.selectAirTicketA01(paramMap);
		if (existing == null) {
			throw new RuntimeException("삭제할 항공권 신청 정보를 찾을 수 없습니다.");
		}
		String curSts = existing.get("reqStsCd");
		if ("AIRSTS03".equals(curSts)) {
			throw new RuntimeException("발권완료된 항공권 신청은 삭제할 수 없습니다.");
		}
		List<Map<String, String>> existingCosts = pm51Mapper.selectAirTicketA03(paramMap);
		if (existingCosts != null && !existingCosts.isEmpty()) {
			throw new RuntimeException("발권·비용 내역이 등록된 항공권 신청은 삭제할 수 없습니다.");
		}
		boolean isHandler = canManageAirTicketIssue(loginUserId);
		if ("AIRSTS02".equals(curSts) && !isHandler) {
			throw new RuntimeException("발권진행 중인 항공권 신청은 발권 담당자(SPECRTS21) 또는 회계 담당자만 삭제할 수 있습니다.");
		}
		if (!isHandler && hasText(loginUserId)) {
			String reqUserId = existing.get("reqUserId");
			String creatId = existing.get("creatId");
			if (!loginUserId.equals(reqUserId) && !loginUserId.equals(creatId)) {
				throw new RuntimeException("본인이 작성한 항공권 신청 또는 발권 담당자만 삭제할 수 있습니다.");
			}
		}

		Map<String, String> delParam = new HashMap<>();
		delParam.put("airReqNo", airReqNo);

		// 1. 비용/탑승자 상세 CASCADE 삭제
		pm51Mapper.deleteAirTicketA03(delParam);
		pm51Mapper.deleteAirTicketA02(delParam);

		// 2. 첨부파일 CASCADE 삭제 (FILE_TRGT_TYP = 'PM5104P01')
		String fileTrgtKey = hasText(existing.get("fileTrgtKey")) ? existing.get("fileTrgtKey") : airReqNo;
		Map<String, String> fileSearchMap = new HashMap<>();
		fileSearchMap.put("fileTrgtTyp", "PM5104P01");
		fileSearchMap.put("fileTrgtKey", fileTrgtKey);
		List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(fileSearchMap);
		if (deleteFileList != null && !deleteFileList.isEmpty()) {
			for (Map<String, String> delFile : deleteFileList) {
				String fKey = delFile.get("fileKey");
				if (!hasText(fKey)) fKey = delFile.get("file_key");
				if (!hasText(fKey)) fKey = delFile.get("FILE_KEY");
				if (hasText(fKey)) {
					cm08Svc.deleteFile(fKey);
				}
			}
		}

		// 3. 외주 작업계획(TB_PM60M02) 연계 항공권 번호 정리
		delParam.put("userId", loginUserId);
		pm51Mapper.clearPm60VndrAirReqNo(delParam);

		// 4. 항공권 요청서 마스터 삭제
		return pm51Mapper.deleteAirTicketA01(delParam);
	}

	private void autoLinkPm60VndrAirReqNo(String airReqNo, String tripReqNo, Map<String, String> paramMap,
			List<Map<String, String>> paxList, String pgmId) {
		if (!hasText(airReqNo)) {
			return;
		}
		String userId = hasText(paramMap.get("userId")) ? paramMap.get("userId").trim()
				: (hasText(paramMap.get("reqUserId")) ? paramMap.get("reqUserId").trim() : "SYSTEM");
		String coCd = hasText(paramMap.get("coCd")) ? paramMap.get("coCd").trim() : "GUN";

		// 1순위: 명시적으로 전달된 vndrRsvNos 또는 요청메모의 [외주작업계획 RV2...] 번호 직접 연계
		String rsvNos = hasText(paramMap.get("vndrRsvNos")) ? paramMap.get("vndrRsvNos").trim() : "";
		if (!hasText(rsvNos) && hasText(paramMap.get("reqRmk"))) {
			java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[외주작업계획\\s+([^\\]]+)\\]").matcher(paramMap.get("reqRmk"));
			if (m.find()) {
				rsvNos = m.group(1).trim();
			}
		}
		if (hasText(rsvNos)) {
			Map<String, String> linkParam = new HashMap<>();
			linkParam.put("airReqNo", airReqNo);
			linkParam.put("rsvNos", rsvNos);
			linkParam.put("userId", userId);
			linkParam.put("pgmId", hasText(pgmId) ? pgmId : "PM5104P01");
			pm51Mapper.linkPm60VndrAirReqNoByRsvNos(linkParam);
		}

		// 2순위: 출장신청서 미연계 외주 탑승자(OUT_SRC_YN='Y')와 미연계 외주작업계획 자동 매칭
		if (!hasText(tripReqNo) && paxList != null && !paxList.isEmpty()) {
			for (Map<String, String> pax : paxList) {
				if (pax == null || !"Y".equals(pax.get("outSrcYn")) || !hasText(pax.get("userNm"))) {
					continue;
				}
				String outDepDt = hasText(pax.get("outDepDtm")) ? pax.get("outDepDtm").replaceAll("[^0-9]", "") : "";
				String inDepDt = hasText(pax.get("inDepDtm")) ? pax.get("inDepDtm").replaceAll("[^0-9]", "") : "";
				if (outDepDt.length() > 8) outDepDt = outDepDt.substring(0, 8);
				if (inDepDt.length() > 8) inDepDt = inDepDt.substring(0, 8);
				if (outDepDt.length() != 8) {
					continue;
				}
				Map<String, String> paxLink = new HashMap<>();
				paxLink.put("coCd", coCd);
				paxLink.put("airReqNo", airReqNo);
				paxLink.put("userNm", pax.get("userNm").trim());
				paxLink.put("compNm", hasText(pax.get("compNm")) ? pax.get("compNm").trim() : "");
				paxLink.put("outDepDt", outDepDt);
				paxLink.put("inDepDt", inDepDt.length() == 8 ? inDepDt : outDepDt);
				paxLink.put("userId", userId);
				paxLink.put("pgmId", hasText(pgmId) ? pgmId : "PM5104P01");
				pm51Mapper.linkPm60VndrAirReqNoByPax(paxLink);
			}
		}
	}

	private String resolveAirAlertUserName(String userId) {
		if (!hasText(userId)) return "";
		Map<String, String> uParam = new HashMap<>();
		uParam.put("userId", userId.trim());
		Map<String, String> uInfo = cm06Mapper.selectUserInfo(uParam);
		if (uInfo != null && hasText(uInfo.get("name"))) {
			return uInfo.get("name").trim();
		}
		return userId.trim();
	}

	@Override
	public void sendAirTicketKakaoAlert(Map<String, Object> notifyContext) {
		if (notifyContext == null || kakao10009Sender == null || kakao10009MessageBuilder == null) return;
		String notifyType = String.valueOf(notifyContext.getOrDefault("notifyType", "NONE"));
		if ("NONE".equals(notifyType)) return;

		try {
			List<String> targetIds = new ArrayList<>();
			Set<String> dedupTargets = new HashSet<>();
			String coCd = String.valueOf(notifyContext.getOrDefault("coCd", "GUN")).trim();
			if (!hasText(coCd)) coCd = "GUN";
			String airReqNo = notifyContext.get("airReqNo") == null ? "" : String.valueOf(notifyContext.get("airReqNo")).trim();
			String tripReqNo = notifyContext.get("tripReqNo") == null ? "" : String.valueOf(notifyContext.get("tripReqNo")).trim();
			String reqTitle = notifyContext.get("reqTitle") == null ? "" : String.valueOf(notifyContext.get("reqTitle")).trim();
			String titleVar;
			String cnts;
			String todoCodeNm;
			String ordrgMngNm;
			String sanctnDiv2;

			if ("REQ".equals(notifyType)) {
				String handlerId = String.valueOf(notifyContext.getOrDefault("handlerId", "")).trim();
				if (hasText(handlerId)) {
					if (dedupTargets.add(handlerId)) targetIds.add(handlerId);
				} else {
					for (String id : selectAirTicketHandlerIds()) {
						if (hasText(id) && dedupTargets.add(id.trim())) targetIds.add(id.trim());
					}
				}
				String reqUserId = String.valueOf(notifyContext.getOrDefault("reqUserId", "")).trim();
				ordrgMngNm = resolveAirAlertUserName(reqUserId);
				titleVar = "항공권 발권";
				String reqDocRef = hasText(tripReqNo) ? (tripReqNo + "/" + airReqNo) : airReqNo;
				cnts = "[" + reqDocRef + "] " + reqTitle
						+ " (탑승 " + notifyContext.getOrDefault("paxCount", 1) + "명)";
				todoCodeNm = "항공권 발권요청";
				sanctnDiv2 = "발권 처리";
			} else if ("ISSUE_DONE".equals(notifyType)) {
				String reqUserId = String.valueOf(notifyContext.getOrDefault("reqUserId", "")).trim();
				if (hasText(reqUserId) && dedupTargets.add(reqUserId)) targetIds.add(reqUserId);
				String handlerId = String.valueOf(notifyContext.getOrDefault("handlerId", "")).trim();
				String issueNo = String.valueOf(notifyContext.getOrDefault("issueNo", "")).trim();
				ordrgMngNm = resolveAirAlertUserName(handlerId);
				titleVar = "항공권 발권완료 확인";
				String doneMainNo = hasText(issueNo) ? issueNo : airReqNo;
				String doneDocRef = hasText(tripReqNo) ? (tripReqNo + "/" + doneMainNo) : doneMainNo;
				cnts = "[" + doneDocRef + "] " + reqTitle;
				todoCodeNm = "항공권 발권완료";
				sanctnDiv2 = "확정 일정 및 e-티켓 확인";
			} else if ("CANCEL".equals(notifyType)) {
				String reqUserId = String.valueOf(notifyContext.getOrDefault("reqUserId", "")).trim();
				String handlerId = String.valueOf(notifyContext.getOrDefault("handlerId", "")).trim();
				String actorId = String.valueOf(notifyContext.getOrDefault("actorId", "")).trim();
				String issueNo = String.valueOf(notifyContext.getOrDefault("issueNo", "")).trim();
				String cancelPaxNms = String.valueOf(notifyContext.getOrDefault("cancelPaxNms", "")).trim();
				String cancelRsn = String.valueOf(notifyContext.getOrDefault("cancelRsn", "")).trim();
				boolean isPartial = "Y".equalsIgnoreCase(String.valueOf(notifyContext.getOrDefault("partialCancelYn", "N")));
				// 요청자 본인이 직접 취소하면 발권담당자에게, 담당자가 취소하면 요청자에게 알림 발송
				if (hasText(actorId) && actorId.equalsIgnoreCase(reqUserId)) {
					if (hasText(handlerId)) {
						if (dedupTargets.add(handlerId)) targetIds.add(handlerId);
					} else {
						for (String id : selectAirTicketHandlerIds()) {
							if (hasText(id) && dedupTargets.add(id.trim())) targetIds.add(id.trim());
						}
					}
				} else if (hasText(reqUserId) && dedupTargets.add(reqUserId)) {
					targetIds.add(reqUserId);
				}
				ordrgMngNm = resolveAirAlertUserName(hasText(actorId) ? actorId : handlerId);
				titleVar = isPartial ? "항공권 부분취소 확인" : "항공권 발권취소 확인";
				String cancelMainNo = hasText(issueNo) ? issueNo : airReqNo;
				String cancelDocRef = hasText(tripReqNo) ? (tripReqNo + "/" + cancelMainNo) : cancelMainNo;
				cnts = "[" + cancelDocRef + "] " + reqTitle
						+ (hasText(cancelPaxNms) ? " / 취소대상: " + cancelPaxNms : "")
						+ (hasText(cancelRsn) ? " / 사유: " + cancelRsn : "");
				todoCodeNm = isPartial ? "항공권 부분취소" : "항공권 발권취소";
				sanctnDiv2 = "취소 내역 확인";
			} else {
				return;
			}

			if (targetIds.isEmpty()) {
				logger.warn("[PM5104 Kakao10009] 수신 대상자 없음: notifyType={}, airReqNo={}", notifyType, airReqNo);
				return;
			}

			Map<String, String> vars = kakao10009MessageBuilder.vars(titleVar, cnts, todoCodeNm, ordrgMngNm, sanctnDiv2);
			String title = kakao10009MessageBuilder.talkTitle(vars);
			String body = kakao10009MessageBuilder.loadBody(coCd);
			String message = kakao10009MessageBuilder.render(body, vars);

			String senderId = "REQ".equals(notifyType)
					? String.valueOf(notifyContext.getOrDefault("reqUserId", "")).trim()
					: ("CANCEL".equals(notifyType)
						? String.valueOf(notifyContext.getOrDefault("actorId", notifyContext.getOrDefault("handlerId", ""))).trim()
						: String.valueOf(notifyContext.getOrDefault("handlerId", "")).trim());

			for (String targetId : targetIds) {
				Map<String, String> uParam = new HashMap<>();
				uParam.put("userId", targetId);
				Map<String, String> uInfo = cm06Mapper.selectUserInfo(uParam);
				if (uInfo == null || !hasText(uInfo.get("telNo"))) {
					logger.warn("[PM5104 Kakao10009] 수신자 휴대전화번호 없음: notifyType={}, targetId={}, airReqNo={}", notifyType, targetId, airReqNo);
					continue;
				}
				String mobile = uInfo.get("telNo");
				String rcvNm = hasText(uInfo.get("name")) ? uInfo.get("name").trim() : targetId;
				Kakao10009Sender.Result sendRes;
				if (kakaoSend) {
					sendRes = kakao10009Sender.send(mobile, title, message, airReqNo, "PM5104");
				} else {
					logger.info("[PM5104 Kakao10009] kakaoSend=false: 실제 발송 없이 OK 이력만 저장: notifyType={}, targetId={}, airReqNo={}",
							notifyType, targetId, airReqNo);
					sendRes = kakao10009Sender.historyOnly();
				}
				if (sendRes != null && sendRes.getMessageId() != null && notificationHistory != null) {
					try {
						Map<String, String> logParam = new HashMap<>();
						logParam.put("mssageId", sendRes.getMessageId());
						logParam.put("rcvId", targetId);
						logParam.put("rcvNm", rcvNm);
						logParam.put("clntCd", "1");
						logParam.put("tmplatDiv", Kakao10009MessageBuilder.TMPLAT_DIV);
						logParam.put("sendgStatus", sendRes.getStatus());
						logParam.put("title", title);
						logParam.put("mssage", message);
						logParam.put("mobile", mobile);
						logParam.put("nameTo", rcvNm);
						logParam.put("creatId", hasText(senderId) ? senderId : targetId);
						logParam.put("creatPgm", "PM5104P01");
						logParam.put("todoNo", airReqNo);
						logParam.put("todoDiv2CodeId", "PM5104");
						notificationHistory.save(logParam);
					} catch (Exception he) {
						logger.warn("[PM5104 Kakao10009] 발송 이력 적재 실패(발송 결과는 유지): targetId={}, err={}", targetId, he.getMessage());
					}
				}
				if (sendRes != null && sendRes.isOk()) {
					logger.info("[PM5104 Kakao10009] 알림톡 발송 성공: notifyType={}, targetId={}, airReqNo={}, messageId={}",
							notifyType, targetId, airReqNo, sendRes.getMessageId());
				} else {
					logger.warn("[PM5104 Kakao10009] 알림톡 발송 실패: notifyType={}, targetId={}, airReqNo={}, status={}, detail={}",
							notifyType, targetId, airReqNo,
							sendRes != null ? sendRes.getStatus() : "NULL",
							sendRes != null ? sendRes.getDetail() : "응답없음");
				}
			}
		} catch (Exception e) {
			logger.warn("[PM5104 Kakao10009] 알림톡 발송 예외 (DB 저장은 정상 완료): {}", e.getMessage());
		}
	}

	private static final String DEFAULT_AIR_HANDLER_MEMO =
			"**아틀란타 >인천 복귀편 09:45 오전비행기 탑승시, 서베너에서 새벽 2시에 출발해야함, 오후 비행기로 확인 후 전달***인천~아틀란타 직항 //0920 출발, 1155 출발, 2355 출발\n"
			+ "**아틀란타 도착이 14시 정도가 좋음\n"
			+ "**AA 항공 연착 심각 > 에어로멕시코로 대체발권 고려 필요\n"
			+ "**최동조 기원님 UA(유나이티드 항공), SKYPASS 미가입 항공이며, 터미널이 달라서 불편/ AA ,DL 외 SKYPASS 가입 항공이면 다 발권 상관없음\n\n"
			+ "**전기 항상 박철홍,박찬민,박민성 -> 인천 출발도착(260930)\n"
			+ "**일정변경(S칸)은 모두 장애로 기입(260930회계팀확인)\n"
			+ "**터키항공은 미리 통로석으로 좌석지정요청하기(대한항공은 알아서들 함)261011\n"
			+ "**여권 유효기간 6개월이상 남아야함!!!\n"
			+ "**인도에서 델리 경유 하지말라고(261015조규언이사요청건)\n"
			+ "****항공권 좌석관련하여 대한항공은 거의 바로됨(통로석이 선점되어 있으면 못해주고//다른항공은 출발 48시간~24시간사이 웹체크 가능한데 탑승자가 직접해야함.회원가입 필요없고 티켓번호나 예약번호만 있으면 다 가능.";

	private static final String DEFAULT_VISA_HANDLER_MEMO =
			"★ B1 비자 발급 예정 인원\n\n"
			+ "최인덕 7월달 출장예정, 9월이후 인터뷰 가능  (폴란드출장중 9/20일복귀)\n"
			+ "임섭효 (B1 비자 인터뷰:7/24 캔슬  , 8월 21일 슬보박~ 9/10일 복귀, 9/21인도 예정\n"
			+ "문득재 - (임섭효 부장님 진행후에 바로)//// 27년3월 신청가능~!!\n"
			+ "배근휘 9월이후 인터뷰 가능  -->멕시코 출장후 9/15복귀\n"
			+ "김경곤 8월달 이후 인터뷰 가능 /사내 →손민성 차장님께 B1 가능 알림 → 날짜 확인요청함";

	@Override
	public Map<String, String> selectAirTicketMemo(Map<String, String> paramMap) {
		String memoKey = hasText(paramMap.get("memoKey")) ? paramMap.get("memoKey").trim() : "AIR_HANDLER_GUIDE";
		Map<String, String> qParam = new HashMap<>();
		qParam.put("memoKey", memoKey);
		Map<String, String> row = pm51Mapper.selectAirTicketMemo(qParam);
		if (row == null) {
			row = new HashMap<>();
			row.put("memoKey", memoKey);
			row.put("memoCnts", "VISA_HANDLER_GUIDE".equals(memoKey) ? DEFAULT_VISA_HANDLER_MEMO : DEFAULT_AIR_HANDLER_MEMO);
		}
		return row;
	}

	@Override
	public int saveAirTicketMemo(Map<String, String> paramMap) throws Exception {
		String loginUserId = hasText(paramMap.get("userId")) ? paramMap.get("userId").trim() : "";
		if (!canManageAirTicketIssue(loginUserId)) {
			throw new RuntimeException("항공권 참고 메모는 지정 담당자(SPECRTS21) 또는 회계 자금담당자(SPECRTS15)만 수정할 수 있습니다.");
		}
		String memoKey = hasText(paramMap.get("memoKey")) ? paramMap.get("memoKey").trim() : "AIR_HANDLER_GUIDE";
		Map<String, String> saveParam = new HashMap<>();
		saveParam.put("memoKey", memoKey);
		saveParam.put("memoCnts", paramMap.get("memoCnts") != null ? paramMap.get("memoCnts") : "");
		saveParam.put("userId", loginUserId);
		return pm51Mapper.mergeAirTicketMemo(saveParam);
	}

	@Override
	public List<Map<String, String>> selectPassportVisaList(Map<String, String> paramMap) {
		List<Map<String, String>> list = pm51Mapper.selectPassportVisaList(paramMap);
		if (list == null || list.isEmpty()) {
			return list;
		}
		List<Map<String, String>> fileRows = pm51Mapper.selectPassportVisaFiles(new HashMap<String, String>());
		Map<String, Map<String, String>> ppFileMap = new HashMap<>();
		Map<String, List<Map<String, String>>> visaFileMap = new HashMap<>();
		if (fileRows != null) {
			for (Map<String, String> f : fileRows) {
				if (f == null) continue;
				String typ = f.get("fileTrgtTyp");
				String key = f.get("fileTrgtKey");
				String fKey = f.get("fileKey");
				if (!hasText(key) || !hasText(fKey)) continue;
				Map<String, String> item = new HashMap<>();
				item.put("fileKey", fKey);
				item.put("fileName", hasText(f.get("fileName")) ? f.get("fileName") : "");
				item.put("coCd", hasText(f.get("coCd")) ? f.get("coCd") : "GUN");
				if ("PM5105_PP".equals(typ)) {
					ppFileMap.put(key, item);
				} else if ("PM5105_VISA".equals(typ)) {
					List<Map<String, String>> vList = visaFileMap.get(key);
					if (vList == null) {
						vList = new ArrayList<>();
						visaFileMap.put(key, vList);
					}
					vList.add(item);
				}
			}
		}
		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		for (Map<String, String> row : list) {
			if (row == null) continue;
			String uid = row.get("userId");
			Map<String, String> pp = hasText(uid) ? ppFileMap.get(uid) : null;
			// CamelMap.put은 SNAKE_CASE를 camelCase로 변환하므로 반드시 SNAKE_CASE 키로 put
			row.put("PASSPORT_FILE_KEY", pp != null ? pp.get("fileKey") : "");
			row.put("PASSPORT_FILE_NAME", pp != null ? pp.get("fileName") : "");
			row.put("PASSPORT_FILE_CO_CD", pp != null ? pp.get("coCd") : "GUN");
			List<Map<String, String>> vList = hasText(uid) ? visaFileMap.get(uid) : null;
			row.put("VISA_FILES_JSON", vList != null && !vList.isEmpty() ? gson.toJson(vList) : "[]");
		}
		return list;
	}

	@Override
	@SuppressWarnings("unchecked")
	public int savePassportVisaList(Map<String, Object> paramMap) throws Exception {
		if (paramMap == null) {
			throw new RuntimeException("저장할 여권/비자 요청 데이터가 없습니다.");
		}
		String loginUserId = paramMap.get("userId") != null ? String.valueOf(paramMap.get("userId")).trim() : "";
		if (!canManageAirTicketIssue(loginUserId)) {
			throw new RuntimeException("여권/비자 관리는 항공권 담당자(SPECRTS21) 또는 회계 담당자(SPECRTS15)만 저장할 수 있습니다.");
		}
		String pgmId = paramMap.get("pgmId") != null && hasText(String.valueOf(paramMap.get("pgmId")))
				? String.valueOf(paramMap.get("pgmId")).trim() : "PM5105M01";
		Object rawList = paramMap.get("list");
		if (!(rawList instanceof List)) {
			throw new RuntimeException("저장할 여권/비자 목록이 없습니다.");
		}
		List<Map<String, Object>> rows = (List<Map<String, Object>>) rawList;
		if (rows.isEmpty()) {
			throw new RuntimeException("저장할 여권/비자 행이 없습니다.");
		}
		int saved = 0;
		List<Map<String, String>> savedUserIds = new ArrayList<>();
		for (int i = 0; i < rows.size(); i++) {
			Map<String, Object> row = rows.get(i);
			if (row == null) continue;
			String clientRowKey = row.get("clientRowKey") != null ? String.valueOf(row.get("clientRowKey")).trim() : "";
			String userId = row.get("userId") != null ? String.valueOf(row.get("userId")).trim() : "";
			String userNm = row.get("userNm") != null ? String.valueOf(row.get("userNm")).trim() : "";
			String compNm = row.get("compNm") != null ? String.valueOf(row.get("compNm")).trim() : "";
			String engNm = row.get("engNm") != null ? String.valueOf(row.get("engNm")).trim() : "";
			if (!hasText(userNm) && !hasText(engNm)) {
				continue;
			}
			if (!hasText(userId)) {
				String keySeed = (hasText(userNm) ? userNm : engNm) + "_" + compNm;
				String hashHex = Integer.toHexString(keySeed.toLowerCase().hashCode()).toUpperCase();
				String alpha = (hasText(engNm) ? engNm : userNm).replaceAll("[^A-Za-z0-9]", "").toUpperCase();
				if (alpha.length() > 18) alpha = alpha.substring(0, 18);
				userId = "PV_" + (hasText(alpha) ? alpha + "_" : "") + hashHex;
				if (userId.length() > 38) userId = userId.substring(0, 38);
			}
			if (!hasText(userNm)) {
				userNm = engNm;
			}
			Map<String, String> saveParam = new HashMap<>();
			saveParam.put("userId", userId);
			saveParam.put("userNm", userNm);
			saveParam.put("compNm", compNm);
			saveParam.put("engNm", engNm);
			saveParam.put("passportNo", row.get("passportNo") != null ? String.valueOf(row.get("passportNo")).trim() : "");
			saveParam.put("passportExpDt", normalizeDigits(row.get("passportExpDt") != null ? String.valueOf(row.get("passportExpDt")) : "", 8));
			saveParam.put("usEstaExpDt", row.get("usEstaExpDt") != null ? String.valueOf(row.get("usEstaExpDt")).trim() : "");
			saveParam.put("usB1b2ExpDt", row.get("usB1b2ExpDt") != null ? String.valueOf(row.get("usB1b2ExpDt")).trim() : "");
			saveParam.put("cnVisaExpDt", row.get("cnVisaExpDt") != null ? String.valueOf(row.get("cnVisaExpDt")).trim() : "");
			saveParam.put("inVisaExpDt", row.get("inVisaExpDt") != null ? String.valueOf(row.get("inVisaExpDt")).trim() : "");
			saveParam.put("trVisaExpDt", row.get("trVisaExpDt") != null ? String.valueOf(row.get("trVisaExpDt")).trim() : "");
			saveParam.put("rmk", row.get("rmk") != null ? String.valueOf(row.get("rmk")).trim() : "");
			saveParam.put("loginUserId", hasText(loginUserId) ? loginUserId : "SYSTEM");
			saveParam.put("pgmId", pgmId);
			pm51Mapper.mergePassportVisa(saveParam);
			Map<String, String> idMap = new HashMap<>();
			idMap.put("clientRowKey", clientRowKey);
			idMap.put("userId", userId);
			savedUserIds.add(idMap);
			saved++;
		}
		if (saved == 0) {
			throw new RuntimeException("저장할 유효한 여권/비자 행(성명 또는 영문명 필수)이 없습니다.");
		}
		paramMap.put("_savedUserIds", savedUserIds);
		return saved;
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public Map<String, Object> savePassportVisaImages(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		String loginUserId = paramMap != null && hasText(paramMap.get("userId")) ? paramMap.get("userId").trim() : "";
		if (!canManageAirTicketIssue(loginUserId)) {
			throw new RuntimeException("여권/비자 이미지는 항공권 담당자(SPECRTS21) 또는 회계 담당자(SPECRTS15)만 저장할 수 있습니다.");
		}
		String targetUserId = paramMap != null && hasText(paramMap.get("targetUserId")) ? paramMap.get("targetUserId").trim() : "";
		if (!hasText(targetUserId)) {
			throw new RuntimeException("이미지를 저장할 대상 사용자 ID가 없습니다.");
		}
		String imgKind = paramMap != null && hasText(paramMap.get("imgKind")) ? paramMap.get("imgKind").trim().toUpperCase() : "";
		if (!"PP".equals(imgKind) && !"VISA".equals(imgKind)) {
			throw new RuntimeException("유효하지 않은 이미지 구분입니다.");
		}
		// Final Pre-Check: 대상 여권/비자 마스터 존재 확인
		Map<String, String> chkParam = new HashMap<>();
		chkParam.put("userId", targetUserId);
		List<Map<String, String>> exists = pm51Mapper.selectPassportVisaList(chkParam);
		if (exists == null || exists.isEmpty()) {
			throw new RuntimeException("대상 여권/비자 정보가 존재하지 않습니다. 먼저 인적정보를 저장해 주세요.");
		}

		String fileTrgtTyp = "PP".equals(imgKind) ? "PM5105_PP" : "PM5105_VISA";
		String replaceAllYn = paramMap.get("replaceAllYn");
		boolean replaceAll = "PP".equals(imgKind) || "Y".equalsIgnoreCase(replaceAllYn);
		String deleteKeysCsv = paramMap.get("deleteFileKeys");

		List<Map<String, String>> existingFiles = pm51Mapper.selectPassportVisaFiles(chkParam);
		Set<String> validExistingKeys = new HashSet<>();
		if (existingFiles != null) {
			for (Map<String, String> f : existingFiles) {
				if (f == null || !fileTrgtTyp.equals(f.get("fileTrgtTyp"))) continue;
				if (hasText(f.get("fileKey"))) {
					validExistingKeys.add(f.get("fileKey").trim());
				}
			}
		}

		int deleted = 0;
		if (replaceAll) {
			for (String fk : validExistingKeys) {
				cm08Svc.deleteFile(fk);
				deleted++;
			}
		} else if (hasText(deleteKeysCsv)) {
			String[] delArr = deleteKeysCsv.split(",");
			for (String rawFk : delArr) {
				String fk = rawFk != null ? rawFk.trim() : "";
				if (hasText(fk) && validExistingKeys.contains(fk)) {
					cm08Svc.deleteFile(fk);
					deleted++;
				}
			}
		}

		int uploaded = 0;
		List<MultipartFile> files = mRequest != null ? mRequest.getFiles("files") : null;
		boolean hasFiles = false;
		if (files != null) {
			for (MultipartFile mf : files) {
				if (mf != null && !mf.isEmpty()) {
					hasFiles = true;
					break;
				}
			}
		}
		if (hasFiles) {
			Map<String, String> fileParam = new HashMap<>();
			fileParam.put("fileTrgtTyp", fileTrgtTyp);
			fileParam.put("fileTrgtKey", targetUserId);
			fileParam.put("coCd", hasText(paramMap.get("coCd")) ? paramMap.get("coCd").trim() : "GUN");
			fileParam.put("userId", loginUserId);
			fileParam.put("comonCd", "FILETREE");
			fileParam.put("pgmId", hasText(paramMap.get("pgmId")) ? paramMap.get("pgmId").trim() : "PM5105M01");
			uploaded = cm08Svc.uploadFile(fileParam, mRequest);
		}

		Map<String, Object> res = new HashMap<>();
		res.put("targetUserId", targetUserId);
		res.put("imgKind", imgKind);
		res.put("deleted", deleted);
		res.put("uploaded", uploaded);
		return res;
	}

	@Override
	public Map<String, String> selectPassportVisaImageFile(String fileKey, String loginUserId) {
		if (!hasText(fileKey)) {
			return null;
		}
		Map<String, String> info = cm08Svc.selectFileInfo(fileKey.trim());
		if (info == null) {
			return null;
		}
		String trgtTyp = info.get("fileTrgtTyp");
		if (!"PM5105_PP".equals(trgtTyp) && !"PM5105_VISA".equals(trgtTyp)) {
			throw new RuntimeException("여권/비자 이미지가 아닌 파일에는 접근할 수 없습니다.");
		}
		return info;
	}

	@Override
	public int deletePassportVisa(Map<String, String> paramMap) throws Exception {
		String loginUserId = paramMap != null && hasText(paramMap.get("loginUserId")) ? paramMap.get("loginUserId").trim() : "";
		if (!canManageAirTicketIssue(loginUserId)) {
			throw new RuntimeException("여권/비자 관리는 항공권 담당자(SPECRTS21) 또는 회계 담당자(SPECRTS15)만 삭제할 수 있습니다.");
		}
		String userId = paramMap != null && hasText(paramMap.get("userId")) ? paramMap.get("userId").trim() : "";
		if (!hasText(userId)) {
			throw new RuntimeException("삭제할 대상 ID가 없습니다.");
		}
		// Final Pre-Check: 실시간 DB 존재 확인
		Map<String, String> chkParam = new HashMap<>();
		chkParam.put("userId", userId);
		List<Map<String, String>> exists = pm51Mapper.selectPassportVisaList(chkParam);
		if (exists == null || exists.isEmpty()) {
			throw new RuntimeException("이미 삭제되었거나 존재하지 않는 여권/비자 정보입니다.");
		}
		// 연계 여권/비자 이미지 CASCADE 삭제
		List<Map<String, String>> existingFiles = pm51Mapper.selectPassportVisaFiles(chkParam);
		if (existingFiles != null) {
			for (Map<String, String> f : existingFiles) {
				if (f != null && hasText(f.get("fileKey"))) {
					cm08Svc.deleteFile(f.get("fileKey").trim());
				}
			}
		}
		return pm51Mapper.deletePassportVisa(chkParam);
	}

}
