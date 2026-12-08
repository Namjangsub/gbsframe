package com.dksys.biz.user.sm.sm22.service;

import java.util.List;
import java.util.Map;

public interface SM22Svc {

    /**
     * AS(유상/무상)·Spare 발주요청 기준 발주/입고/물류 체크리스트 목록 조회
     */
    List<Map<String, Object>> selectAsSpareChecklist(Map<String, Object> paramMap);

    /**
     * 발주요청번호(REQ_NO) 기준 발주 내역 목록 조회
     */
    List<Map<String, Object>> selectOrderListByReqNo(Map<String, Object> paramMap);

    /**
     * 발주요청번호(REQ_NO) 기준 입고 내역 목록 조회
     */
    List<Map<String, Object>> selectInListByReqNo(Map<String, Object> paramMap);

    /**
     * 발주요청번호(REQ_NO) 기준 물류요청 내역 목록 조회
     */
    List<Map<String, Object>> selectLgistListByReqNo(Map<String, Object> paramMap);

    /**
     * 체크리스트 물류상태/일자/송장/담당자/비고 저장 (단일 트랜잭션 + Final Pre-Check)
     */
    int saveChecklist(Map<String, Object> paramMap) throws Exception;
}
