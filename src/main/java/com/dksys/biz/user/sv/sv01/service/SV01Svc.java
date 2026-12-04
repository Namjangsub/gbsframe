package com.dksys.biz.user.sv.sv01.service;

import java.util.List;
import java.util.Map;

public interface SV01Svc {

    /** 설문 마스터 목록 조회 */
    List<Map<String, Object>> selectSurveyList(Map<String, Object> paramMap);

    /** 설문 상세 + 선택지(조직도 부서 연동 포함) + 본인 참여 여부 조회 */
    Map<String, Object> selectSurveyFormData(Map<String, Object> paramMap);

    /** 설문 익명 응답 제출 (단일 트랜잭션 + Final Pre-Check + 익명 분리 저장) */
    int submitSurveyResponse(Map<String, Object> paramMap);

    /** 설문 설정 저장 (신규 등록 / 수정) */
    Map<String, Object> saveSurveyConfig(Map<String, Object> paramMap);

    /** 설문 상태 변경 (OPEN / CLOSED) */
    int updateSurveyStatus(Map<String, Object> paramMap);

    /** 설문 결과 통계 및 교차분석/서술형 목록 조회 */
    Map<String, Object> selectSurveyAnalytics(Map<String, Object> paramMap);

    /** 설문 대상자 및 참여 현황 조회 */
    Map<String, Object> selectSurveyTargetList(Map<String, Object> paramMap);

    /** 대상자 추가용 사내 재직 임직원 후보 조회 */
    List<Map<String, Object>> selectCandidateUserList(Map<String, Object> paramMap);

    /** 설문 대상자 일괄 지정 (전체/부서/선택 사원) */
    Map<String, Object> addSurveyTargets(Map<String, Object> paramMap);

    /** 설문 대상자 제외 (미참여자만 허용) */
    int deleteSurveyTargets(Map<String, Object> paramMap);

    /** 선택 설문 대상자 일괄 카카오톡 알림톡 발송 및 발송일시 갱신 */
    Map<String, Object> sendSurveyKakao(Map<String, Object> paramMap);
}
