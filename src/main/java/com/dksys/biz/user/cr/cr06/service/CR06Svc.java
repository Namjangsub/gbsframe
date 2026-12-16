package com.dksys.biz.user.cr.cr06.service;

import java.util.List;
import java.util.Map;

import org.springframework.web.multipart.MultipartHttpServletRequest;

public interface CR06Svc {

	// 그리드 카운트
	int grid1_selectCount(Map<String, String> paramMap);

	// 그리드 리스트
	List<Map<String, String>> grid1_selectList(Map<String, String> paramMap);

	// 팝업 일괄등록 대상 조회
	List<Map<String, Object>> select_insert_target_modal(Map<String, String> paramMap);

	// 수정/상세 마스터 조회
	Map<String, Object> select_cr06_Info(Map<String, String> paramMap);

	// 수정/상세 그리드 조회
	List<Map<String, Object>> select_cr06_Info_Dtl(Map<String, String> paramMap);

	// 계좌번호 조회
	List<Map<String, Object>> selectBkacCd(Map<String, String> paramMap);

	// 일괄 등록 (매출확정 + 매출세금계산서 + 수금 누락단계 자동 보완 단일 트랜잭션)
	Map<String, Object> insert_cr06(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	// 일괄 수정 (마스터 일자/결제정보/계산서출력정보/비고/첨부파일)
	int update_cr06(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

	// 일괄 삭제 (배치 세트 역순 원자 삭제)
	int delete_cr06(Map<String, String> paramMap) throws Exception;
}
