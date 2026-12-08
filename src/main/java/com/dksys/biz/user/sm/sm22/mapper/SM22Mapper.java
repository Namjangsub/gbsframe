package com.dksys.biz.user.sm.sm22.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SM22Mapper {

    /**
     * AS(유상/무상)·Spare 발주요청 기준 발주/입고/물류 체크리스트 목록 조회
     */
    List<Map<String, Object>> selectAsSpareChecklist(Map<String, Object> paramMap);

    /**
     * 발주요청번호(REQ_NO) 기준 발주 내역 목록 조회 (다건 선택 팝업용)
     */
    List<Map<String, Object>> selectOrderListByReqNo(Map<String, Object> paramMap);

    /**
     * 발주요청번호(REQ_NO) 기준 입고 내역 목록 조회 (다건 선택 팝업용)
     */
    List<Map<String, Object>> selectInListByReqNo(Map<String, Object> paramMap);

    /**
     * 발주요청번호(REQ_NO) 기준 물류요청 내역 목록 조회 (다건 선택 팝업용)
     */
    List<Map<String, Object>> selectLgistListByReqNo(Map<String, Object> paramMap);

    /**
     * Final Pre-Check: 원천 발주요청서(TB_QM01M01) 존재 및 AS/Spare 분류 여부 조회
     */
    Map<String, Object> selectQmReqForPreCheck(Map<String, Object> paramMap);

    /**
     * Final Pre-Check: 물류상태 공통코드(CM05: LGISTSTS) 유효성 확인
     */
    int selectValidLgistStsCount(Map<String, Object> paramMap);

    /**
     * Final Pre-Check: 기존 체크리스트(TB_SM22M01) 최신 버전 조회 (동시성 점검)
     */
    Map<String, Object> selectChecklistForPreCheck(Map<String, Object> paramMap);

    /**
     * 체크리스트(TB_SM22M01) 저장 (MERGE)
     */
    int mergeChecklist(Map<String, Object> paramMap);
}
