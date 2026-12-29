package com.dksys.biz.user.pm.pm51.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PM51Mapper {

	int selectTripReqListCount(Map<String, String> paramMap);

	List<Map<String, String>> selectTripReqList(Map<String, String> paramMap);

	int selectTripStatusListCount(Map<String, String> paramMap);

	List<Map<String, String>> selectTripStatusList(Map<String, String> paramMap);

	Map<String, String> selectTripReqM01(Map<String, String> paramMap);
	
	List<Map<String, String>> selectTripRptExpenseSummaryByReqNo(Map<String, String> paramMap);

	List<Map<String, String>> selectTripReqD01(Map<String, String> paramMap);

	List<Map<String, String>> selectTripReqD02(Map<String, String> paramMap);

	List<Map<String, String>> selectTripReqD03(Map<String, String> paramMap);

	int insertTripReqD03(Map<String, String> paramMap);

	int updateTripReqD03TripCond(Map<String, String> paramMap);

	int deleteTripReqD03(Map<String, String> paramMap);

	int insertTripReqHistM01(Map<String, String> paramMap);

	int insertTripReqHistD01(Map<String, String> paramMap);

	int insertTripReqHistD02(Map<String, String> paramMap);

	int selectTripReqHistCount(Map<String, String> paramMap);

	int selectTripReqNextRevNo(Map<String, String> paramMap);

	int insertTripReqM01(Map<String, String> paramMap);

	int insertTripReqD01(Map<String, String> paramMap);

	int insertTripReqD02(Map<String, String> paramMap);

	int updateTripReqM01(Map<String, String> paramMap);

	int updateTripReqPayAmounts(Map<String, String> paramMap);

	int updateTripReqAprvStsCd(Map<String, String> paramMap);
	int updateTripRptAprvStsCd(Map<String, String> paramMap);

	// 일반결재(2190)+관리부서결재(2191)가 모두 완료되었는지 여부 ('Y'/'N')
	String selectTripReqAllApprovalDone(Map<String, String> paramMap);

	int updateTripReqPayDone(Map<String, String> paramMap);

	int updateTripReqPayCancel(Map<String, String> paramMap);

	int updateTripReqPayCancelMngApproval(Map<String, String> paramMap);

	int updateTripReqSalesInfo(Map<String, String> paramMap);

	int deleteTripReqD01(Map<String, String> paramMap);

	int deleteTripReqD02(Map<String, String> paramMap);

	int deleteTripReqM01(Map<String, String> paramMap);

	List<Map<String, String>> selectApprovalChk(Map<String, String> paramMap);

	List<Map<String, String>> selectApprovalMngChk(Map<String, String> paramMap);

	int deleteTripReqApprovalLines(Map<String, String> paramMap);

	int deleteTripReqMngApprovalLines(Map<String, String> paramMap);

	int deleteTripReqH(Map<String, String> paramMap);

	int deleteTripReqH02(Map<String, String> paramMap);

	int deleteTripReqH03(Map<String, String> paramMap);

	List<Map<String, String>> selectSignResUserlstInit(Map<String, String> paramMap);

	String selectTripRptSalesCd(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptPayExpenseSum(Map<String, String> paramMap);

	int selectTripRptEatCntSum(Map<String, String> paramMap);

	Map<String, String> selectTripRptTravelerExpenseSum(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptTravelerApprovalLines(Map<String, String> paramMap);

	int selectTripRptListCount(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptList(Map<String, String> paramMap);

	List<Map<String, String>> selectTripReqForRpt(Map<String, String> paramMap);

	Map<String, String> selectTripRptM01(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptD01(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptD02(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptD03(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptD04(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptD05(Map<String, String> paramMap);

	List<Map<String, String>> selectTripRptD06(Map<String, String> paramMap);

	int insertTripRptM01(Map<String, String> paramMap);

	int insertTripRptD02(Map<String, String> paramMap);

	int insertTripRptD01(Map<String, String> paramMap);

	int insertTripRptD03(Map<String, String> paramMap);

	int insertTripRptD04(Map<String, String> paramMap);

	int insertTripRptD05(Map<String, String> paramMap);

	int insertTripRptD06(Map<String, String> paramMap);

	int deleteTripRptD03(Map<String, String> paramMap);

	int deleteTripRptD04(Map<String, String> paramMap);

	int deleteTripRptD05(Map<String, String> paramMap);

	int deleteTripRptD06(Map<String, String> paramMap);

	int updateTripRptM01(Map<String, String> paramMap);

	int updateTripRptMngEval(Map<String, String> paramMap);

	int deleteTripRptD02(Map<String, String> paramMap);

	int deleteTripRptD01(Map<String, String> paramMap);

	int deleteTripRptM01(Map<String, String> paramMap);

	int selectTripRptExists(Map<String, String> paramMap);

	int selectTripRptPaidExists(Map<String, String> paramMap);

	List<Map<String, Object>> selectTripExpenseStatusList(Map<String, Object> paramMap);

	List<Map<String, Object>> selectTripExpenseOccupiedByOther(Map<String, Object> paramMap);

	int updateTripExpenseStatusClearForPay(Map<String, String> paramMap);
	int updateTripExpenseStatusLinkForPay(Map<String, String> paramMap);

	int updateTripExpenseStatus(Map<String, Object> paramMap);

	int updateTripRptAcctSettle(Map<String, Object> paramMap);

	int updateTripRptPayDone(Map<String, String> paramMap);

	int updateTripRptPayCancel(Map<String, String> paramMap);

	int updateTripRptPayCancelApproval(Map<String, String> paramMap);

	// 지급완료 취소 시 TB_PM01D01 지급 관련 필드 일괄 초기화 (복명서번호 기준)
	int clearTripExpenseStatusByRptNo(Map<String, String> paramMap);

	List<Map<String, String>> selectTripDateOverlapList(Map<String, String> paramMap);

	List<Map<String, String>> selectTripScheduleByMonth(Map<String, String> paramMap);

	Map<String, String> selectSalesCodeWbsSchedule(Map<String, String> paramMap);

	String selectAmDocIdByTripReqNo(Map<String, String> paramMap);

	Map<String, String> selectAmDocInfoByTripReqNo(Map<String, String> paramMap);

	int deleteAmApprovalLinesByBizKey(Map<String, String> paramMap);

	int deleteAmApprovalDocByBizKey(Map<String, String> paramMap);

	List<Map<String, String>> selectTrnContractList(Map<String, String> paramMap);

	// 항공권 신청·발권 및 비용관리 (PM5104)
	int selectAirTicketListCount(Map<String, String> paramMap);

	List<Map<String, String>> selectAirTicketList(Map<String, String> paramMap);

	List<Map<String, String>> selectAirTicketListByTripReq(Map<String, String> paramMap);

	Map<String, String> selectAirTicketA01(Map<String, String> paramMap);

	List<Map<String, String>> selectAirTicketA02(Map<String, String> paramMap);

	List<Map<String, String>> selectAirTicketA03(Map<String, String> paramMap);

	String selectNextAirIssueNo(Map<String, String> paramMap);

	int insertAirTicketA01(Map<String, String> paramMap);

	int updateAirTicketA01(Map<String, String> paramMap);

	int updateAirTicketA01Issue(Map<String, String> paramMap);

	int updateAirTicketA01Cancel(Map<String, String> paramMap);

	int deleteAirTicketA01(Map<String, String> paramMap);
	int clearPm60VndrAirReqNo(Map<String, String> paramMap);

	int linkPm60VndrAirReqNoByRsvNos(Map<String, String> paramMap);

	int linkPm60VndrAirReqNoByPax(Map<String, String> paramMap);

	int insertAirTicketA02(Map<String, String> paramMap);

	int updateAirTicketA02Itinerary(Map<String, String> paramMap);

	int deleteAirTicketA02(Map<String, String> paramMap);

	int insertAirTicketA03(Map<String, String> paramMap);

	int deleteAirTicketA03(Map<String, String> paramMap);

	Map<String, String> selectAirTicketMemo(Map<String, String> paramMap);

	int mergeAirTicketMemo(Map<String, String> paramMap);

	// 개인별 여권/비자 관리 (PM5105)
	List<Map<String, String>> selectPassportVisaList(Map<String, String> paramMap);

	List<Map<String, String>> selectPassportVisaFiles(Map<String, String> paramMap);

	int mergePassportVisa(Map<String, String> paramMap);

	int deletePassportVisa(Map<String, String> paramMap);
}
