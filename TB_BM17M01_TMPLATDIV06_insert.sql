-- ====================================================================
-- [검토용 초안 - 실행하지 말 것. 사용자 검토 후 DBA/사용자가 직접 실행. 테스트 DB -> 운영 DB 순서로 각각 실행]
-- 카카오 알림톡 템플릿 10009('업무확인요청Ver0.2') 전용 발송 본문 템플릿 신규 등록
--
-- 배경
--   - 기존 TMPLATDIV05(구 결재완료 본문)는 다른 화면(PC PM5101P01/PM5102P01, 모바일 CM1601P01_M/PM0801P01_M/PM5101P01_M/PM5102P01_M/WB2401P11_M)이
--     계속 사용하므로 변경하지 않는다.
--   - 10009 발송(static/js/global.js commKaKaoSendTodo)은 KAKAO_TODO_TMPLAT_DIV = 'TMPLATDIV06' 본문을 읽는다.
--   - 본문 조회: bm18.xml selectMaxMessageIdTodoCompleted 가 TB_BM17M01 에서 TMPLAT_DIV 로 MAX(MSSAGE_DESC) 를 읽는다
--     -> TMPLATDIV06 은 반드시 **한 행만** 등록할 것(여러 행이면 문자열 MAX 값이 선택되어 엉뚱한 본문이 나갈 수 있음).
--
-- 등록 순서: (1) 공통코드 TMPLATDIV06  ->  (2) 알림톡 템플릿 본문(TB_BM17M01)
-- 화면으로 등록해도 된다: (1) 공통코드 관리(CM05, 그룹 TMPLATDIV) (2) 알림톡템플릿관리(BM1701)
--
-- 주의 (검토 필요)
--   1) 본문 줄바꿈은 LF(CHR(10)) 로 작성했다. 카카오 템플릿 10009 원문과 한 글자까지 같아야 하므로
--      현재 TMPLATDIV05 본문의 줄바꿈(0단계 SELECT 의 HAS_CR/HAS_LF)과 카카오 원문 방식에 맞춰 조정할 것.
--   2) 아래 INSERT 는 TMPLATDIV05 행의 값(CODE_KIND, CODE_RPRC, CO_CD, USE_YN 등)을 복제한다.
--      복제 원본 행이 없거나 여러 개면 0단계 결과를 보고 값을 직접 지정할 것.
--   3) SORT_NO 는 TMPLATDIV05 와 같은 값을 복제한다. 필요하면 공통코드 화면에서 조정.
-- ====================================================================

-- 0) 사전 확인 -------------------------------------------------------
-- 0-1) 공통코드 TMPLATDIV 계열 현황 (TMPLATDIV06 이 이미 있으면 (1) 건너뜀)
SELECT CODE_ID, CODE_NM, CODE_KIND, CODE_RPRC, CODE_DESC, CODE_ETC, SORT_NO, USE_YN, DZ_CODE
  FROM TB_CM05M01
 WHERE CODE_ID LIKE 'TMPLATDIV%'
 ORDER BY CODE_ID;

-- 0-2) TMPLATDIV05 / TMPLATDIV06 본문 현황 (줄바꿈 CR/LF 확인 포함)
SELECT FILE_TRGT_KEY, CO_CD, TMPLAT_DIV, APP_NO, APP_CMPLET_YN, USE_YN,
       LENGTH(MSSAGE_DESC)         AS MSG_LEN,
       INSTR(MSSAGE_DESC, CHR(13)) AS HAS_CR,
       INSTR(MSSAGE_DESC, CHR(10)) AS HAS_LF,
       MSSAGE_DESC
  FROM TB_BM17M01
 WHERE TMPLAT_DIV IN ('TMPLATDIV05', 'TMPLATDIV06');

-- (1) 공통코드 TMPLATDIV06 등록 ----------------------------------------
-- TMPLATDIV05 행의 분류값을 복제한다. (이미 존재하면 0건 삽입)
INSERT INTO TB_CM05M01
       (CODE_ID, CODE_NM, CODE_KIND, CODE_DESC, CODE_RPRC, CODE_ETC, SORT_NO, USE_YN,
        CREAT_ID, CREAT_PGM, CREAT_DTTM, DZ_CODE)
SELECT 'TMPLATDIV06',
       '업무확인요청(10009)',
       S.CODE_KIND,
       '카카오 템플릿 10009 업무확인요청Ver0.2 발송 본문',
       S.CODE_RPRC,
       S.CODE_ETC,
       S.SORT_NO,
       S.USE_YN,
       'admin',
       'SQL_TMPLATDIV06',
       SYSDATE,
       S.DZ_CODE
  FROM TB_CM05M01 S
 WHERE S.CODE_ID = 'TMPLATDIV05'
   AND NOT EXISTS (SELECT 1 FROM TB_CM05M01 X WHERE X.CODE_ID = 'TMPLATDIV06');

-- (2) 알림톡 템플릿 본문(TB_BM17M01) 등록 -----------------------------
-- TMPLATDIV05 의 최신 1행에서 CO_CD/APP_NO/APP_CMPLET_YN/USE_YN 을 복제하고 본문만 새 템플릿으로 한다.
-- FILE_TRGT_KEY 는 insertMessageTempl 과 같은 방식(MAX+1). 이미 TMPLATDIV06 행이 있으면 삽입하지 않는다.
INSERT INTO TB_BM17M01
       (FILE_TRGT_KEY, CO_CD, TMPLAT_DIV, APP_NO, APP_CMPLET_YN, MSSAGE_DESC, USE_YN,
        CREAT_ID, CREAT_PGM, CREAT_DTTM, UDT_ID, UDT_PGM, UDT_DTTM)
SELECT (SELECT NVL(MAX(FILE_TRGT_KEY), 0) + 1 FROM TB_BM17M01),
       T.CO_CD,
       'TMPLATDIV06',
       T.APP_NO,
       T.APP_CMPLET_YN,
       '내용 : #{cnts}' || CHR(10)
    || '업무 : #{todoCodeNm}' || CHR(10)
    || '요청일시 : #{sendDt}' || CHR(10)
    || '요청자 : #{ordrgMngNm}' || CHR(10)
    || CHR(10)
    || '#{sanctnDiv2} 바랍니다.' || CHR(10)
    || CHR(10)
    || '(주)건양아이티티/051-312-2400',
       T.USE_YN,
       'admin', 'SQL_TMPLATDIV06', SYSDATE,
       'admin', 'SQL_TMPLATDIV06', SYSDATE
  FROM (SELECT * FROM TB_BM17M01
         WHERE TMPLAT_DIV = 'TMPLATDIV05'
         ORDER BY CREAT_DTTM DESC) T
 WHERE ROWNUM = 1
   AND NOT EXISTS (SELECT 1 FROM TB_BM17M01 X WHERE X.TMPLAT_DIV = 'TMPLATDIV06');

-- (3) 등록 결과 확인 (공통코드 1행, 본문 1행이어야 한다) ------------------
-- SELECT CODE_ID, CODE_NM, CODE_KIND, CODE_RPRC, USE_YN FROM TB_CM05M01 WHERE CODE_ID = 'TMPLATDIV06';
-- SELECT FILE_TRGT_KEY, CO_CD, TMPLAT_DIV, USE_YN, MSSAGE_DESC FROM TB_BM17M01 WHERE TMPLAT_DIV = 'TMPLATDIV06';
-- COMMIT;   -- 확인 후 수동 커밋 (잘못되면 ROLLBACK)
