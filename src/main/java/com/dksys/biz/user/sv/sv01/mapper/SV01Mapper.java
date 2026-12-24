package com.dksys.biz.user.sv.sv01.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SV01Mapper {

    /** 설문 마스터 목록 조회 */
    List<Map<String, Object>> selectSurveyList(Map<String, Object> paramMap);

    /** 설문 마스터 단건 조회 */
    Map<String, Object> selectSurveyInfo(Map<String, Object> paramMap);

    /** 설문 ID 존재 건수 조회 */
    int selectSurveyCount(Map<String, Object> paramMap);

    /** 신규 설문 ID 채번 */
    String selectNextSurveyId(Map<String, Object> paramMap);

    /** 설문 마스터 등록 */
    int insertSurveyConfig(Map<String, Object> paramMap);

    /** 설문 마스터 수정 */
    int updateSurveyConfig(Map<String, Object> paramMap);

    /** 설문 진행 상태 변경 (OPEN / CLOSED) */
    int updateSurveyStatus(Map<String, Object> paramMap);

    /** 조직도(TB_CM04M01) 부서 목록 조회 */
    List<Map<String, Object>> selectOrgDeptList(Map<String, Object> paramMap);

    /** 로그인 사용자 설문 참여 여부 조회 (TB_SV01P01) */
    int selectParticipateCount(Map<String, Object> paramMap);

    /** 설문별 총 참여자 수 조회 (TB_SV01P01) */
    int selectTotalParticipateCount(Map<String, Object> paramMap);

    /** 설문 참여 이력 등록 (중복 제출 방지 전용, 응답 본문과 키 분리) */
    int insertParticipateHistory(Map<String, Object> paramMap);

    /** 설문 익명 응답 본문 등록 (USER_ID 미저장) */
    int insertSurveyResponse(Map<String, Object> paramMap);

    /** 설문 익명 응답 본문 목록 조회 (통계/교차분석/서술형/엑셀용) */
    List<Map<String, Object>> selectSurveyResponseList(Map<String, Object> paramMap);

    /** 설문 사전 지정 대상자 총원 조회 (TB_SV01T01) */
    int selectSurveyTargetTotalCount(Map<String, Object> paramMap);

    /** 특정 사용자의 설문 대상자 지정 여부 조회 */
    int selectIsSurveyTarget(Map<String, Object> paramMap);

    /** 설문 대상자 및 참여 여부 현황 목록 조회 */
    List<Map<String, Object>> selectSurveyTargetList(Map<String, Object> paramMap);

    /** 설문 사전 지정 대상자 소속 부서 목록 조회 (필터 자동 설정용) */
    List<Map<String, Object>> selectSurveyTargetDeptList(Map<String, Object> paramMap);

    /** 대상자 지정/필터용 조직도 활성 부서 목록 조회 */
    List<Map<String, Object>> selectTargetDeptList(Map<String, Object> paramMap);

    /** 대상자 추가용 사내 재직 임직원 후보 목록 조회 */
    List<Map<String, Object>> selectCandidateUserList(Map<String, Object> paramMap);

    /** 설문 대상자 단건 등록 (중복 무시 MERGE) */
    int mergeSurveyTarget(Map<String, Object> paramMap);

    /** 설문 대상자 일괄 등록 (전체 재직자 또는 특정 부서/하위 부서) */
    int insertSurveyTargetsByScope(Map<String, Object> paramMap);

    /** 설문 대상자 단건 제외 */
    int deleteSurveyTarget(Map<String, Object> paramMap);

    /** 카카오톡 발송용 대상자 단건 정보(휴대전화번호 포함) 조회 */
    Map<String, Object> selectSurveyTargetForKakao(Map<String, Object> paramMap);

    /** 설문 대상자 카카오톡 최근 발송일시·누적 발송횟수 갱신 */
    int updateTargetKakaoSendInfo(Map<String, Object> paramMap);

    /** 설문 대상자 설문내용 열람 이력(최초/최근 열람일시, 열람횟수, 열람채널) 갱신 */
    int updateTargetViewInfo(Map<String, Object> paramMap);

    /** 설문 응답자 본인 프로필 조회 (기명 설문 자동 표기 및 저장용) */
    Map<String, Object> selectSurveyUserProfile(Map<String, Object> paramMap);
}
