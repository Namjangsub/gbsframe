package com.dksys.biz.user.pm.pm51.service;

import java.util.List;
import java.util.Map;

import org.springframework.web.multipart.MultipartHttpServletRequest;

public interface PM51Svc {

	int selectTripReqListCount(Map<String, String> paramMap);

	List<Map<String, String>> selectTripReqList(Map<String, String> paramMap);

	int selectTripStatusListCount(Map<String, String> paramMap);

	List<Map<String, String>> selectTripStatusList(Map<String, String> paramMap);

	Map<String, Object> selectTripReqDtl(Map<String, String> paramMap);

	int insertTripReq(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	int updateTripReq(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	int insertTripReqChg(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	int deleteTripReq(Map<String, String> paramMap) throws Exception;

	int updateTripReqPayDone(Map<String, String> paramMap) throws Exception;

	int updateTripReqPayCancel(Map<String, String> paramMap) throws Exception;

	List<Map<String, String>> selectSignResUserlstInit(Map<String, String> paramMap);

	int selectTripRptListCount(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptList(Map<String, String> paramMap);

	List<Map<String, String>> selectTripReqForRpt(Map<String, String> paramMap);

	Map<String, Object> selectTripRptDtl(Map<String, String> paramMap);

	int insertTripRpt(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	int updateTripRpt(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	int deleteTripRpt(Map<String, String> paramMap) throws Exception;

	Map<String, Object> selectTripRptPaySummary(Map<String, String> paramMap);

	int updateTripRptMngEval(Map<String, String> paramMap) throws Exception;

	int updateTripReqSalesInfo(Map<String, String> paramMap) throws Exception;

	List<Map<String, Object>> selectTripExpenseStatusList(Map<String, Object> paramMap);

	int updateTripExpenseStatus(Map<String, Object> paramMap) throws Exception;

	int updateTripRptAcctSettle(Map<String, Object> paramMap) throws Exception;

	Map<String, Object> approveTripRptApprovalLine(Map<String, String> paramMap) throws Exception;

	int updateTripRptPayCancel(Map<String, String> paramMap) throws Exception;

	List<Map<String, String>> selectTripDateOverlapList(Map<String, String> paramMap);

	List<Map<String, String>> selectTripScheduleByMonth(Map<String, String> paramMap);

	Map<String, String> selectSalesCodeWbsSchedule(Map<String, String> paramMap);

	List<Map<String, String>> selectTrnContractList(Map<String, String> paramMap);

	// 항공권 신청·발권 및 비용관리 (PM5104)
	int selectAirTicketListCount(Map<String, String> paramMap);

	List<Map<String, String>> selectAirTicketList(Map<String, String> paramMap);

	List<Map<String, String>> selectAirTicketListByTripReq(Map<String, String> paramMap);

	Map<String, Object> selectAirTicketDtl(Map<String, String> paramMap);

	String selectNextAirIssueNo(Map<String, String> paramMap);

	Map<String, Object> saveAirTicketReq(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	Map<String, Object> saveAirTicketIssue(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	Map<String, Object> cancelAirTicketReq(Map<String, String> paramMap) throws Exception;

	int deleteAirTicketReq(Map<String, String> paramMap) throws Exception;

	void sendAirTicketKakaoAlert(Map<String, Object> notifyContext);

	Map<String, String> selectAirTicketMemo(Map<String, String> paramMap);

	int saveAirTicketMemo(Map<String, String> paramMap) throws Exception;

	// 개인별 여권/비자 관리 (PM5105)
	List<Map<String, String>> selectPassportVisaList(Map<String, String> paramMap);

	int savePassportVisaList(Map<String, Object> paramMap) throws Exception;

	Map<String, Object> savePassportVisaImages(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	Map<String, String> selectPassportVisaImageFile(String fileKey, String loginUserId);

	int deletePassportVisa(Map<String, String> paramMap) throws Exception;
}
