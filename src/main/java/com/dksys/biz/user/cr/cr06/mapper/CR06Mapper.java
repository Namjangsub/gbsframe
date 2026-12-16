package com.dksys.biz.user.cr.cr06.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CR06Mapper {

	// 그리드 카운트
	int grid1_selectCount(Map<String, String> paramMap);

	// 그리드 리스트
	List<Map<String, String>> grid1_selectList(Map<String, String> paramMap);

	// 팝업 일괄등록 대상 조회 (상태별 누락단계 자동 판별)
	List<Map<String, Object>> select_insert_target_modal(Map<String, String> paramMap);

	// 수정/상세 마스터 조회
	Map<String, Object> select_cr06_Info(Map<String, String> paramMap);

	// 수정/상세 그리드 조회
	List<Map<String, Object>> select_cr06_Info_Dtl(Map<String, String> paramMap);

	// 계좌번호 조회
	List<Map<String, Object>> selectBkacCd(Map<String, String> paramMap);

	// Final Pre-Check: 월마감 조회 (TB_SD07M01)
	Map<String, Object> select_month_close_chk(Map<String, String> paramMap);

	// Final Pre-Check: 수금계획 실시간 상태·잔액 조회
	Map<String, Object> select_plan_realtime_status(Map<String, String> paramMap);

	// Final Pre-Check: 기확정 미발행 매출확정 상세 실시간 조회
	Map<String, Object> select_unbilled_dcsn_info(Map<String, String> paramMap);

	// Final Pre-Check: 일괄등록 세트 마스터 실시간 조회
	Map<String, Object> select_cr06_batch_info(Map<String, String> paramMap);

	// Final Pre-Check: 일괄삭제 전 타 계산서 결합 여부 확인
	int select_cr06_other_bill_cnt(Map<String, String> paramMap);

	// 채번 - 매출확정(TB_CR03M01)
	int select_cr03_seq_next(Map<String, String> paramMap);

	String select_cr03_next_no(Map<String, String> paramMap);

	// 채번 - 매출계산서(TB_CR04M01)
	int select_cr04_seq_next(Map<String, String> paramMap);

	String select_cr04_next_no(Map<String, String> paramMap);

	// 채번 - 수금(TB_CR05M01)
	int select_cr05_seq_next(Map<String, String> paramMap);

	String select_cr05_next_no(Map<String, String> paramMap);

	// INSERT - 매출확정(TB_CR03M01/D01)
	int insert_cr03_master(Map<String, String> paramMap);

	int insert_cr03_dtl(Map<String, String> paramMap);

	// INSERT - 매출계산서(TB_CR04M01/D01) 및 TB_CR03D01 역갱신
	int insert_cr04_master(Map<String, String> paramMap);

	int insert_cr04_dtl(Map<String, String> paramMap);

	int update_cr03_dtl_bill_no(Map<String, String> paramMap);

	// INSERT - 수금(TB_CR05M01/D01)
	int insert_cr05_master(Map<String, String> paramMap);

	int insert_cr05_dtl(Map<String, String> paramMap);

	// UPDATE - 일괄 마스터 수정
	int update_cr03_master(Map<String, String> paramMap);

	int update_cr04_master(Map<String, String> paramMap);

	int update_cr05_master(Map<String, String> paramMap);

	// DELETE - 일괄 역순 삭제
	int delete_cr05_dtl_all(Map<String, String> paramMap);

	int delete_cr05_master(Map<String, String> paramMap);

	int clear_cr03_dtl_bill_no(Map<String, String> paramMap);

	int delete_cr04_dtl_all(Map<String, String> paramMap);

	int delete_cr04_master(Map<String, String> paramMap);

	int delete_cr03_dtl_all(Map<String, String> paramMap);

	int delete_cr03_master(Map<String, String> paramMap);
}
