/**
 * SV01 설문처리 공통 모듈 (PC / 모바일 / 결과분석 공용)
 * - 문항 메타데이터(코드/라벨), 분기 로직(Skip Logic), Q14 최대 2개/상호배타 제어,
 *   유효성 검증 및 포커스 대상 반환, 진행률 계산을 단일 소스로 관리한다.
 */
(function (window, $) {
    'use strict';

    var SV01Common = {};

    SV01Common.TENURE_OPTIONS = [
        { code: 'LT1Y',    label: '1년 미만' },
        { code: '1_3Y',    label: '1년 이상 ~ 3년 미만' },
        { code: '3_5Y',    label: '3년 이상 ~ 5년 미만' },
        { code: '5_10Y',   label: '5년 이상 ~ 10년 미만' },
        { code: 'GE10Y',   label: '10년 이상' },
        { code: 'NO_RESP', label: '응답하지 않음' }
    ];

    SV01Common.FREQ_OPTIONS = [
        { code: 'DAILY', label: '매일 사용함' },
        { code: 'W2_4',  label: '주 2~4회 사용함' },
        { code: 'W1',    label: '주 1회 정도 사용함' },
        { code: 'M1_3',  label: '월 1~3회 사용함' },
        { code: 'RARE',  label: '거의 사용하지 않음 (월 1회 미만)' },
        { code: 'NEVER', label: '전혀 사용하지 않음 (→ Q8로 바로 이동)' }
    ];

    SV01Common.PERIOD_OPTIONS = [
        { code: 'LT1M', label: '1개월 미만' },
        { code: '1_3M', label: '1개월 이상 ~ 3개월 미만' },
        { code: '3_6M', label: '3개월 이상 ~ 6개월 미만' },
        { code: '6_12M', label: '6개월 이상 ~ 1년 미만' },
        { code: 'GE1Y', label: '1년 이상' }
    ];

    SV01Common.ENV_OPTIONS = [
        { code: 'PC',     label: '사내 PC (웹 브라우저 또는 전용 프로그램)' },
        { code: 'MOBILE', label: '모바일·태블릿 기기' },
        { code: 'BOTH',   label: 'PC와 모바일·태블릿을 비슷하게 병행' },
        { code: 'ETC',    label: '기타 (직접 입력)' }
    ];

    SV01Common.REASON_OPTIONS = [
        { code: 'UNRELATED',    label: '현재 담당 업무와 관련이 없음' },
        { code: 'LEGACY_HABIT', label: '기존 업무 방식({LEGACY})이 더 익숙하거나 빠름' },
        { code: 'NO_GUIDE',     label: '시스템 사용 방법을 잘 모르거나 안내가 부족함' },
        { code: 'FIT_GAP',      label: '업무에 필요한 기능이 없거나 실제 업무 절차와 맞지 않음' },
        { code: 'ERROR_ACCESS', label: '접속·권한 문제 또는 시스템 오류·속도 저하가 잦음' },
        { code: 'ETC',          label: '기타 (직접 입력)' }
    ];

    SV01Common.TIME_CHG_OPTIONS = [
        { code: 'DOWN50', label: '50% 이상 단축됨' },
        { code: 'DOWN20', label: '20% ~ 49% 단축됨' },
        { code: 'DOWN1',  label: '1% ~ 19% 단축됨' },
        { code: 'SAME',   label: '변화 없음' },
        { code: 'UP',     label: '오히려 증가함' },
        { code: 'NA',     label: '비교 불가 (시스템 사용 전 해당 업무 경험 없음)' }
    ];

    SV01Common.WEEKLY_CHG_OPTIONS = [
        { code: 'SAVE5H',    label: '주당 5시간 이상 단축' },
        { code: 'SAVE2_5H',  label: '주당 2 ~ 5시간 단축' },
        { code: 'SAVE1_2H',  label: '주당 1 ~ 2시간 단축' },
        { code: 'SAVE_LT1H', label: '주당 1시간 미만 단축' },
        { code: 'SAME',      label: '변화 없음' },
        { code: 'UP',        label: '오히려 시간 증가' },
        { code: 'NA',        label: '비교 불가 (시스템 사용 전 해당 업무 경험 없음)' }
    ];

    SV01Common.FOLLOWUP_OPTIONS = [
        { code: 'DIRECT', label: '예, 직접 면담·화면 확인 가능합니다 (빠른 개선 희망)' },
        { code: 'MSG',    label: '메신저·서면 문의 정도는 가능합니다' },
        { code: 'NONE',   label: '설문 내용으로만 참고해 주세요 (별도 연락 불필요)' }
    ];

    SV01Common.getTenureOptions = function (isAnon) {
        if (isAnon) {
            return SV01Common.TENURE_OPTIONS;
        }
        var list = [];
        for (var i = 0; i < SV01Common.TENURE_OPTIONS.length; i++) {
            if (SV01Common.TENURE_OPTIONS[i].code !== 'NO_RESP') {
                list.push(SV01Common.TENURE_OPTIONS[i]);
            }
        }
        return list;
    };

    SV01Common.Q10_ITEMS = [
        { key: 'q101', no: 'Q10-1', label: '단순 반복 작업의 감소 정도' },
        { key: 'q102', no: 'Q10-2', label: '업무 처리 중 오류 및 누락 감소 정도' },
        { key: 'q103', no: 'Q10-3', label: '필요한 자료·정보 검색 및 확인의 신속성' },
        { key: 'q104', no: 'Q10-4', label: '부서 내·타 부서와의 협업 및 인수인계 원활성' },
        { key: 'q105', no: 'Q10-5', label: '본인 및 팀의 업무 진행 상황 파악 용이성' },
        { key: 'q106', no: 'Q10-6', label: '전반적인 업무 부담(피로도) 경감 정도' }
    ];

    SV01Common.Q10_SCALES = [
        { code: '1',  shortLabel: '1 (매우 악화)', fullLabel: '1점 (매우 악화됨)' },
        { code: '2',  shortLabel: '2 (다소 악화)', fullLabel: '2점 (다소 악화됨)' },
        { code: '3',  shortLabel: '3 (변화 없음)', fullLabel: '3점 (변화 없음)' },
        { code: '4',  shortLabel: '4 (다소 개선)', fullLabel: '4점 (다소 개선됨)' },
        { code: '5',  shortLabel: '5 (매우 개선)', fullLabel: '5점 (매우 개선됨)' },
        { code: 'NA', shortLabel: '해당 없음',      fullLabel: '해당 없음' }
    ];

    SV01Common.Q12_ITEMS = [
        { key: 'q121', no: 'Q12-1', label: '화면 구성과 메뉴가 직관적이어서 사용하기 쉽다.' },
        { key: 'q122', no: 'Q12-2', label: '속도 저하나 오류 없이 안정적으로 작동한다.' },
        { key: 'q123', no: 'Q12-3', label: '업무에 필요한 정보와 기능에 빠르게 접근할 수 있다.' },
        { key: 'q124', no: 'Q12-4', label: '시스템 사용을 위한 매뉴얼, 안내, 교육이 충분하다.' }
    ];

    SV01Common.Q12_SCALES = [
        { code: '1',  shortLabel: '1 (전혀 아님)', fullLabel: '1점 (전혀 그렇지 않다)' },
        { code: '2',  shortLabel: '2 (그렇지 않음)', fullLabel: '2점 (그렇지 않다)' },
        { code: '3',  shortLabel: '3 (보통)',      fullLabel: '3점 (보통이다)' },
        { code: '4',  shortLabel: '4 (그렇다)',    fullLabel: '4점 (그렇다)' },
        { code: '5',  shortLabel: '5 (매우 그렇다)', fullLabel: '5점 (매우 그렇다)' },
        { code: 'NA', shortLabel: '해당 없음',      fullLabel: '해당 없음' }
    ];

    SV01Common.Q13_OPTIONS = [
        { code: '1', label: '매우 불만족 (1점)' },
        { code: '2', label: '불만족 (2점)' },
        { code: '3', label: '보통 (3점)' },
        { code: '4', label: '만족 (4점)' },
        { code: '5', label: '매우 만족 (5점)' }
    ];

    SV01Common.PAIN_OPTIONS = [
        { code: 'PERF_ERR',    label: '처리 속도 지연 또는 잦은 오류 발생' },
        { code: 'COMPLEX_UI',  label: '화면 구성이 복잡하거나 사용법이 어려움' },
        { code: 'PROC_GAP',    label: '실제 업무 절차와 시스템 기능이 맞지 않음' },
        { code: 'INTEGRATION', label: '기존 타 시스템·문서(엑셀 등)와의 연동 부족' },
        { code: 'SEARCH_GAP',  label: '원하는 정보 검색 및 조회 기능 미흡' },
        { code: 'AUTH_ADMIN',  label: '권한 신청·승인 등 관리 절차의 번거로움' },
        { code: 'EDU_MANUAL',  label: '사용자 교육 및 매뉴얼 부족' },
        { code: 'NO_PAIN',     label: '특별한 불편 사항 없음' },
        { code: 'ETC',         label: '기타 (직접 입력)' }
    ];

    SV01Common.PRIORITY_OPTIONS = [
        { code: 'PERF',        label: '기존 기능의 오류 수정 및 처리 속도 개선' },
        { code: 'UI',          label: '화면(UI) 및 사용 편의성 개선' },
        { code: 'NEW_FUNC',    label: '부족한 업무 기능의 신규 추가' },
        { code: 'INTEGRATION', label: '타 시스템 및 데이터 연동 강화' },
        { code: 'EDU',         label: '사용자 교육 및 매뉴얼 보강' },
        { code: 'ETC',         label: '기타 (직접 입력)' }
    ];

    SV01Common.AI_RAG_FUNC_OPTIONS = [
        { code: 'ERP_GUIDE',     label: 'ERP 메뉴·화면 사용법 및 업무 절차 즉시 안내' },
        { code: 'DOC_SEARCH',    label: '사내 규정·매뉴얼·표준서(인사/총무/품질/보안 등) 빠른 검색 및 요약' },
        { code: 'TECH_DRAWING',  label: '도면·BOM·설계 이력·과거 프로젝트 기술 자료 검색 및 참조' },
        { code: 'DATA_QA',       label: '수주·원가·자재·생산·일정 등 ERP 실시간 현황 자연어 질의 및 요약' },
        { code: 'TROUBLE_CASE',  label: '과거 문제발생·불량·클레임·A/S 조치 이력 검색 및 원인/대책 추천' },
        { code: 'DOC_DRAFT',     label: '보고서·품의서·작업일보·회의록·이메일 초안 자동 작성 지원' },
        { code: 'EXCEL_SUMMARY', label: '엑셀/문서 파일 업로드 후 자동 분석·비교·요약' },
        { code: 'NONE',          label: '특별히 바라는 기능 없음 / 아직 잘 모르겠음' },
        { code: 'ETC',           label: '기타 (직접 입력)' }
    ];

    SV01Common.AI_EMBED_DOC_OPTIONS = [
        { code: 'ERP_MANUAL',    label: 'GBS ERP 화면별 사용 매뉴얼 및 FAQ' },
        { code: 'COMPANY_RULE',  label: '사규·인사/복리후생·출장/휴가·경비 처리 규정' },
        { code: 'DESIGN_BOM',    label: '설계 표준·도면·사양서·BOM·부품 카탈로그' },
        { code: 'QUALITY_ISSUE', label: '품질 기준서·검사 성적서·문제관리(WB24/QM) 및 조치 이력' },
        { code: 'SALES_COST',    label: '수주·견적·목표원가·거래처 이력 및 계약 기준' },
        { code: 'PROD_WORK',     label: '공정 표준·작업지시·작업일보·설비/안전 매뉴얼' },
        { code: 'NONE',          label: '특별히 없음 / 아직 잘 모르겠음' },
        { code: 'ETC',           label: '기타 (직접 입력)' }
    ];

    SV01Common.escHtml = function (val) {
        if (val === null || val === undefined) return '';
        return String(val)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    };

    /**
     * 설문 대상 문구 중복('전 임직원 임직원 여러분') 방지 포맷터
     */
    SV01Common.formatTargetAudience = function (scope) {
        var s = $.trim(scope || '전 임직원');
        if (s.indexOf('여러분') >= 0) {
            return s;
        }
        if (s.indexOf('임직원') >= 0 || s.indexOf('직원') >= 0) {
            return s + ' 여러분';
        }
        return s + ' 임직원 여러분';
    };

    /**
     * 설문 기간 표시 포맷터 (PC/모바일/관리자/출력 공용)
     */
    SV01Common.formatPeriodText = function (startDt, endDt) {
        var s = $.trim(startDt || '');
        var e = $.trim(endDt || '');
        if (s && e) {
            return s + ' ~ ' + e + ' 까지';
        }
        if (e) {
            return e + ' 까지';
        }
        if (s) {
            return s + ' ~ (종료일 미지정)';
        }
        return '';
    };

    /**
     * UTF-8 실제 바이트 길이 계산 (Tibero VARCHAR2 BYTE 한도 사전 점검용)
     */
    SV01Common.getUtf8Bytes = function (str) {
        if (!str) return 0;
        var s = String(str);
        var bytes = 0;
        for (var i = 0; i < s.length; i++) {
            var code = s.charCodeAt(i);
            if (code <= 0x7f) {
                bytes += 1;
            } else if (code <= 0x7ff) {
                bytes += 2;
            } else if (code >= 0xd800 && code <= 0xdbff) {
                // surrogate pair (이모지 등 4바이트)
                bytes += 4;
                i++;
            } else {
                bytes += 3;
            }
        }
        return bytes;
    };

    SV01Common.labelOf = function (groupKey, code, legacyMethod) {
        if (!code) return '';
        if (code === 'NO_RESP') return '응답하지 않음';
        if (code === 'ETC') return '기타';
        if (code === 'NA') return '해당 없음';

        var map = {
            tenure:   SV01Common.TENURE_OPTIONS,
            freq:     SV01Common.FREQ_OPTIONS,
            period:   SV01Common.PERIOD_OPTIONS,
            env:      SV01Common.ENV_OPTIONS,
            reason:    SV01Common.REASON_OPTIONS,
            timeChg:   SV01Common.TIME_CHG_OPTIONS,
            weeklyChg: SV01Common.WEEKLY_CHG_OPTIONS,
            followup:  SV01Common.FOLLOWUP_OPTIONS,
            q10:       SV01Common.Q10_ITEMS,
            q12:      SV01Common.Q12_ITEMS,
            sat:      SV01Common.Q13_OPTIONS,
            pain:     SV01Common.PAIN_OPTIONS,
            priority: SV01Common.PRIORITY_OPTIONS,
            aiRag:    SV01Common.AI_RAG_FUNC_OPTIONS,
            aiEmbed:  SV01Common.AI_EMBED_DOC_OPTIONS
        };
        var list = map[groupKey] || [];
        for (var i = 0; i < list.length; i++) {
            var item = list[i];
            if (item.code === code || item.key === code) {
                var lbl = item.label;
                if (groupKey === 'reason' && code === 'LEGACY_HABIT') {
                    lbl = lbl.replace('{LEGACY}', legacyMethod || '기존 방식');
                }
                return lbl;
            }
        }
        return code;
    };

    /**
     * Q4 분기 로직(Skip Logic) 상태 반환
     * - NEVER: Q5~Q7 숨김, Q8 표시, Q9~Q15 숨김 (Q16~Q17로 이동)
     * - M1_3 / RARE: Q5~Q7 표시, Q8 표시, Q9~Q17 표시
     * - DAILY / W2_4 / W1 / 미선택: Q5~Q7 표시, Q8 숨김, Q9~Q17 표시
     */
    SV01Common.getSkipState = function (q4Freq) {
        var isNever = (q4Freq === 'NEVER');
        var showQ8 = (q4Freq === 'M1_3' || q4Freq === 'RARE' || q4Freq === 'NEVER');
        return {
            isNever: isNever,
            showQ8: showQ8,
            hideUsageAndEval: isNever
        };
    };

    /**
     * Q14 최대 2개 선택 제한 + '특별한 불편 사항 없음(NO_PAIN)' 상호 배타 처리
     */
    SV01Common.enforceQ14Selection = function ($root, changedCheckbox) {
        var $checks = $root.find('input[name="q14Pains"]');
        var $changed = $(changedCheckbox);
        var val = $changed.val();

        if ($changed.is(':checked')) {
            if (val === 'NO_PAIN') {
                $checks.not('[value="NO_PAIN"]').prop('checked', false);
            } else {
                $checks.filter('[value="NO_PAIN"]').prop('checked', false);
                var checkedList = $checks.filter(':checked');
                if (checkedList.length > 2) {
                    $changed.prop('checked', false);
                    alert('Q14(가장 큰 불편 사항)은 최대 2개까지만 선택할 수 있습니다.');
                    return false;
                }
            }
        }
        var etcChecked = $checks.filter('[value="ETC"]').is(':checked');
        $root.find('#q14PainsEtc').prop('disabled', !etcChecked).toggleClass('sv-disabled-input', !etcChecked);
        if (!etcChecked) {
            $root.find('#q14PainsEtc').val('');
        }
        return true;
    };

    /**
     * Q17 생성형 AI RAG 챗봇 희망 기능: 최대 3개 제한 + NONE 상호 배타
     */
    SV01Common.enforceQAiRagSelection = function ($root, changedCheckbox) {
        var $checks = $root.find('input[name="qAiRagFuncs"]');
        var $changed = $(changedCheckbox);
        var val = $changed.val();

        if ($changed.is(':checked')) {
            if (val === 'NONE') {
                $checks.not('[value="NONE"]').prop('checked', false);
            } else {
                $checks.filter('[value="NONE"]').prop('checked', false);
                if ($checks.filter(':checked').length > 3) {
                    $changed.prop('checked', false);
                    alert('Q17(RAG 챗봇에서 바라는 기능)은 최대 3개까지만 선택할 수 있습니다.');
                    return false;
                }
            }
        }
        var etcChecked = $checks.filter('[value="ETC"]').is(':checked');
        $root.find('#qAiRagFuncsEtc').prop('disabled', !etcChecked).toggleClass('sv-disabled-input', !etcChecked);
        if (!etcChecked) {
            $root.find('#qAiRagFuncsEtc').val('');
        }
        return true;
    };

    /**
     * Q18 RAG 우선 임베딩 사내 자료: NONE 상호 배타
     */
    SV01Common.enforceQAiEmbedSelection = function ($root, changedCheckbox) {
        var $checks = $root.find('input[name="qAiEmbedDocs"]');
        var $changed = $(changedCheckbox);
        var val = $changed.val();

        if ($changed.is(':checked')) {
            if (val === 'NONE') {
                $checks.not('[value="NONE"]').prop('checked', false);
            } else {
                $checks.filter('[value="NONE"]').prop('checked', false);
            }
        }
        var etcChecked = $checks.filter('[value="ETC"]').is(':checked');
        $root.find('#qAiEmbedDocsEtc').prop('disabled', !etcChecked).toggleClass('sv-disabled-input', !etcChecked);
        if (!etcChecked) {
            $root.find('#qAiEmbedDocsEtc').val('');
        }
        return true;
    };

    /**
     * 기타 직접입력 필드 활성/비활성 동기화
     */
    SV01Common.syncEtcInputs = function ($root) {
        var pairs = [
            { inputName: 'q1Dept',       type: 'radio',    etcId: '#q1DeptEtc' },
            { inputName: 'q2Job',        type: 'radio',    etcId: '#q2JobEtc' },
            { inputName: 'q6Funcs',      type: 'checkbox', etcId: '#q6FuncsEtc' },
            { inputName: 'q7Env',        type: 'radio',    etcId: '#q7EnvEtc' },
            { inputName: 'q8Reasons',    type: 'checkbox', etcId: '#q8ReasonsEtc' },
            { inputName: 'q14Pains',     type: 'checkbox', etcId: '#q14PainsEtc' },
            { inputName: 'q15Priority',  type: 'radio',    etcId: '#q15PriorityEtc' },
            { inputName: 'qAiRagFuncs',  type: 'checkbox', etcId: '#qAiRagFuncsEtc' },
            { inputName: 'qAiEmbedDocs', type: 'checkbox', etcId: '#qAiEmbedDocsEtc' }
        ];
        for (var i = 0; i < pairs.length; i++) {
            var p = pairs[i];
            var active = $root.find('input[name="' + p.inputName + '"][value="ETC"]').is(':checked');
            var $etc = $root.find(p.etcId);
            $etc.prop('disabled', !active).toggleClass('sv-disabled-input', !active);
            if (!active) {
                $etc.val('');
            }
        }
    };

    /**
     * Q12에서 1(전혀 아님) 또는 2(그렇지 않음)를 선택한 항목 목록 반환
     */
    SV01Common.getQ12NegativeItems = function ($root) {
        var neg = [];
        for (var i = 0; i < SV01Common.Q12_ITEMS.length; i++) {
            var item = SV01Common.Q12_ITEMS[i];
            var v = $root.find('input[name="' + item.key + '"]:checked').val() || '';
            if (v === '1' || v === '2') {
                neg.push(item);
            }
        }
        return neg;
    };

    /**
     * Q12 부정(1~2점) 선택 시 개선 요청 의견 입력란 노출/초기화 제어
     */
    SV01Common.syncQ12ImproveBox = function ($root) {
        var $box = $root.find('#q12ImproveBox');
        if (!$box.length) return;
        var neg = SV01Common.getQ12NegativeItems($root);
        if (neg.length > 0) {
            var tags = [];
            for (var i = 0; i < neg.length; i++) {
                tags.push(neg[i].no);
            }
            $root.find('#q12NegItemsTxt').text('선택 항목: ' + tags.join(', '));
            $box.show();
        } else {
            $box.hide();
            $root.find('#q12NegItemsTxt').text('');
            $root.find('#q12ImproveTxt').val('');
        }
    };

    /**
     * 진행률 계산 (필수 문항 기준 %)
     */
    SV01Common.calcProgress = function ($root, opts) {
        var isAnon = !!(opts && opts.anonYn === 'Y');
        var includeAi = !!(opts && opts.aiSecYn === 'Y');
        var q4Freq = $root.find('input[name="q4Freq"]:checked').val() || '';
        var st = SV01Common.getSkipState(q4Freq);

        var totalReq = 0;
        var doneReq = 0;

        // Q4
        totalReq += 1;
        if (q4Freq) doneReq += 1;

        if (st.showQ8) {
            totalReq += 1;
            if ($root.find('input[name="q8Reasons"]:checked').length > 0) doneReq += 1;
        }

        if (!st.hideUsageAndEval) {
            // Q5, Q6, Q7, Q9, Q9-1, Q13, Q14, Q15 (8문항) + Q10(6) + Q12(4) = 18문항
            var singleNames = ['q5Period', 'q7Env', 'q9TimeChg', 'q9WeeklyChg', 'q13Satisfaction', 'q15Priority'];
            for (var i = 0; i < singleNames.length; i++) {
                totalReq += 1;
                if ($root.find('input[name="' + singleNames[i] + '"]:checked').length > 0) doneReq += 1;
            }
            var multiNames = ['q6Funcs', 'q14Pains'];
            for (var j = 0; j < multiNames.length; j++) {
                totalReq += 1;
                if ($root.find('input[name="' + multiNames[j] + '"]:checked').length > 0) doneReq += 1;
            }
            for (var a = 0; a < SV01Common.Q10_ITEMS.length; a++) {
                totalReq += 1;
                if ($root.find('input[name="' + SV01Common.Q10_ITEMS[a].key + '"]:checked').length > 0) doneReq += 1;
            }
            for (var b = 0; b < SV01Common.Q12_ITEMS.length; b++) {
                totalReq += 1;
                if ($root.find('input[name="' + SV01Common.Q12_ITEMS[b].key + '"]:checked').length > 0) doneReq += 1;
            }
            if (SV01Common.getQ12NegativeItems($root).length > 0) {
                totalReq += 1;
                if ($.trim($root.find('#q12ImproveTxt').val() || '')) doneReq += 1;
            }
        }

        // 기명 설문 공통 필수 문항 (Q16-1 후속 협의 의향)
        if (!isAnon) {
            totalReq += 1;
            if ($root.find('input[name="q16FollowupYn"]:checked').length > 0) doneReq += 1;
        }

        // 생성형 AI · RAG 챗봇 공통 필수 문항 (AI 섹션 포함 설문에 한함)
        if (includeAi) {
            totalReq += 2;
            if ($root.find('input[name="qAiRagFuncs"]:checked').length > 0) doneReq += 1;
            if ($root.find('input[name="qAiEmbedDocs"]:checked').length > 0) doneReq += 1;
        }

        var percent = totalReq > 0 ? Math.round((doneReq / totalReq) * 100) : 0;
        return { done: doneReq, total: totalReq, percent: percent };
    };

    /**
     * 폼 데이터 수집 및 유효성 검증
     */
    SV01Common.collectAndValidate = function ($root, surveyId, channelCd, opts) {
        var isAnon = !!(opts && opts.anonYn === 'Y');
        var includeAi = !!(opts && opts.aiSecYn === 'Y');

        function checkedVal(name) {
            return $root.find('input[name="' + name + '"]:checked').val() || '';
        }
        function checkedMulti(name) {
            var arr = [];
            $root.find('input[name="' + name + '"]:checked').each(function () {
                arr.push($(this).val());
            });
            return arr;
        }
        function textVal(sel) {
            return $.trim($root.find(sel).val() || '');
        }
        function fail(msg, focusSel) {
            return { ok: false, message: msg, focusSelector: focusSel };
        }

        var hasQ1 = $root.find('input[name="q1Dept"]').length > 0;
        var q1Dept = hasQ1 ? (checkedVal('q1Dept') || 'NO_RESP') : '';
        var q1DeptEtc = q1Dept === 'ETC' ? textVal('#q1DeptEtc') : '';
        if (q1Dept === 'ETC' && !q1DeptEtc) {
            return fail('Q1 소속 부서의 [기타] 내용을 입력해 주세요.', '#q1DeptEtc');
        }

        var hasQ2 = $root.find('input[name="q2Job"]').length > 0;
        var q2Job = hasQ2 ? (checkedVal('q2Job') || 'NO_RESP') : 'NO_RESP';
        var q2JobEtc = q2Job === 'ETC' ? textVal('#q2JobEtc') : '';
        if (q2Job === 'ETC' && !q2JobEtc) {
            return fail('Q2 주요 직무의 [기타] 내용을 입력해 주세요.', '#q2JobEtc');
        }

        var q3Tenure = checkedVal('q3Tenure') || 'NO_RESP';

        var q4Freq = checkedVal('q4Freq');
        if (!q4Freq) {
            return fail('Q4(최근 1개월 시스템 사용 빈도)를 선택해 주세요.', 'input[name="q4Freq"]:first');
        }

        var st = SV01Common.getSkipState(q4Freq);

        var q5Period = '';
        var q6Arr = [];
        var q6FuncsEtc = '';
        var q7Env = '';
        var q7EnvEtc = '';
        var q8Arr = [];
        var q8ReasonsEtc = '';
        var q9TimeChg = '';
        var q9MainTask = '';
        var q9WeeklyChg = '';
        var q10Vals = {};
        var q11BeforeTxt = '';
        var q11ChangeTxt = '';
        var q12Vals = {};
        var q12ImproveTxt = '';
        var q13Satisfaction = '';
        var q14Arr = [];
        var q14PainsEtc = '';
        var q15Priority = '';
        var q15PriorityEtc = '';

        if (!st.hideUsageAndEval) {
            q5Period = checkedVal('q5Period');
            if (!q5Period) {
                return fail('Q5(실제 업무 사용 기간)를 선택해 주세요.', 'input[name="q5Period"]:first');
            }

            q6Arr = checkedMulti('q6Funcs');
            if (q6Arr.length === 0) {
                return fail('Q6(주로 활용하는 업무 또는 기능)을 1개 이상 선택해 주세요.', 'input[name="q6Funcs"]:first');
            }
            if ($.inArray('ETC', q6Arr) >= 0) {
                q6FuncsEtc = textVal('#q6FuncsEtc');
                if (!q6FuncsEtc) {
                    return fail('Q6 [기타] 항목의 내용을 입력해 주세요.', '#q6FuncsEtc');
                }
            }

            q7Env = checkedVal('q7Env');
            if (!q7Env) {
                return fail('Q7(주 사용 환경)을 선택해 주세요.', 'input[name="q7Env"]:first');
            }
            if (q7Env === 'ETC') {
                q7EnvEtc = textVal('#q7EnvEtc');
                if (!q7EnvEtc) {
                    return fail('Q7 [기타] 환경 내용을 입력해 주세요.', '#q7EnvEtc');
                }
            }
        }

        if (st.showQ8) {
            q8Arr = checkedMulti('q8Reasons');
            if (q8Arr.length === 0) {
                return fail('Q8(사용하지 않거나 적게 사용하는 이유)을 1개 이상 선택해 주세요.', 'input[name="q8Reasons"]:first');
            }
            if ($.inArray('ETC', q8Arr) >= 0) {
                q8ReasonsEtc = textVal('#q8ReasonsEtc');
                if (!q8ReasonsEtc) {
                    return fail('Q8 [기타] 사유를 입력해 주세요.', '#q8ReasonsEtc');
                }
            }
        }

        if (!st.hideUsageAndEval) {
            q9TimeChg = checkedVal('q9TimeChg');
            if (!q9TimeChg) {
                return fail('Q9(업무 처리 시간 변화)를 선택해 주세요.', 'input[name="q9TimeChg"]:first');
            }

            q9MainTask = textVal('#q9MainTask');
            q9WeeklyChg = checkedVal('q9WeeklyChg');
            if (!q9WeeklyChg) {
                return fail('Q9-1(대표 업무 주간 소요 시간 변화)을 선택해 주세요.', 'input[name="q9WeeklyChg"]:first');
            }

            for (var i = 0; i < SV01Common.Q10_ITEMS.length; i++) {
                var item10 = SV01Common.Q10_ITEMS[i];
                var v10 = checkedVal(item10.key);
                if (!v10) {
                    return fail(item10.no + '(' + item10.label + ') 척도를 선택해 주세요.', 'input[name="' + item10.key + '"]:first');
                }
                q10Vals[item10.key] = v10;
            }

            q11BeforeTxt = textVal('#q11BeforeTxt');
            q11ChangeTxt = textVal('#q11ChangeTxt');

            for (var j = 0; j < SV01Common.Q12_ITEMS.length; j++) {
                var item12 = SV01Common.Q12_ITEMS[j];
                var v12 = checkedVal(item12.key);
                if (!v12) {
                    return fail(item12.no + '(' + item12.label + ') 척도를 선택해 주세요.', 'input[name="' + item12.key + '"]:first');
                }
                q12Vals[item12.key] = v12;
            }

            var q12NegItems = SV01Common.getQ12NegativeItems($root);
            if (q12NegItems.length > 0) {
                q12ImproveTxt = textVal('#q12ImproveTxt');
                if (!q12ImproveTxt) {
                    var negNos = [];
                    for (var n = 0; n < q12NegItems.length; n++) {
                        negNos.push(q12NegItems[n].no);
                    }
                    return fail('Q12(' + negNos.join(', ') + ')에서 1점(전혀 아님) 또는 2점(그렇지 않음)을 선택하셨습니다.\n구체적인 개선 요청 의견을 입력해 주세요.', '#q12ImproveTxt');
                }
            }

            q13Satisfaction = checkedVal('q13Satisfaction');
            if (!q13Satisfaction) {
                return fail('Q13(전반적인 만족도)을 선택해 주세요.', 'input[name="q13Satisfaction"]:first');
            }

            q14Arr = checkedMulti('q14Pains');
            if (q14Arr.length === 0) {
                return fail('Q14(가장 큰 불편 사항)을 선택해 주세요. (최대 2개)', 'input[name="q14Pains"]:first');
            }
            if (q14Arr.length > 2) {
                return fail('Q14(가장 큰 불편 사항)은 최대 2개까지만 선택할 수 있습니다.', 'input[name="q14Pains"]:first');
            }
            if ($.inArray('ETC', q14Arr) >= 0) {
                q14PainsEtc = textVal('#q14PainsEtc');
                if (!q14PainsEtc) {
                    return fail('Q14 [기타] 불편 사항을 입력해 주세요.', '#q14PainsEtc');
                }
            }

            q15Priority = checkedVal('q15Priority');
            if (!q15Priority) {
                return fail('Q15(최우선 개선 항목)을 선택해 주세요.', 'input[name="q15Priority"]:first');
            }
            if (q15Priority === 'ETC') {
                q15PriorityEtc = textVal('#q15PriorityEtc');
                if (!q15PriorityEtc) {
                    return fail('Q15 [기타] 우선 개선 항목을 입력해 주세요.', '#q15PriorityEtc');
                }
            }
        }

        // Q16-1 기명 설문 후속 협의 의향
        var q16TargetMenu = textVal('#q16TargetMenu');
        var q16FollowupYn = isAnon ? '' : checkedVal('q16FollowupYn');
        if (!isAnon && !q16FollowupYn) {
            return fail('Q16-1(전산실 후속 협의 의향)을 선택해 주세요.', 'input[name="q16FollowupYn"]:first');
        }

        // 생성형 AI · RAG 챗봇 문항 검증 (AI 섹션 포함 설문에만 적용)
        var qAiRagArr = [];
        var qAiRagFuncsEtc = '';
        var qAiEmbedArr = [];
        var qAiEmbedDocsEtc = '';
        var qAiNewSvcTxt = '';
        var qAiConcernTxt = '';

        if (includeAi) {
            qAiRagArr = checkedMulti('qAiRagFuncs');
            if (qAiRagArr.length === 0) {
                return fail('Q17(생성형 AI RAG 챗봇에서 바라는 기능)을 선택해 주세요. (최대 3개)', 'input[name="qAiRagFuncs"]:first');
            }
            if (qAiRagArr.length > 3) {
                return fail('Q17(생성형 AI RAG 챗봇에서 바라는 기능)은 최대 3개까지만 선택할 수 있습니다.', 'input[name="qAiRagFuncs"]:first');
            }
            if ($.inArray('ETC', qAiRagArr) >= 0) {
                qAiRagFuncsEtc = textVal('#qAiRagFuncsEtc');
                if (!qAiRagFuncsEtc) {
                    return fail('Q17 [기타] 희망 기능을 입력해 주세요.', '#qAiRagFuncsEtc');
                }
            }

            qAiEmbedArr = checkedMulti('qAiEmbedDocs');
            if (qAiEmbedArr.length === 0) {
                return fail('Q18(RAG 챗봇에 우선 임베딩되었으면 하는 사내 자료)을 선택해 주세요.', 'input[name="qAiEmbedDocs"]:first');
            }
            if ($.inArray('ETC', qAiEmbedArr) >= 0) {
                qAiEmbedDocsEtc = textVal('#qAiEmbedDocsEtc');
                if (!qAiEmbedDocsEtc) {
                    return fail('Q18 [기타] 희망 사내 자료를 입력해 주세요.', '#qAiEmbedDocsEtc');
                }
            }
            qAiNewSvcTxt = textVal('#qAiNewSvcTxt');
            qAiConcernTxt = textVal('#qAiConcernTxt');
        }

        var payload = {
            surveyId:        surveyId,
            channelCd:       channelCd || 'PC',
            q1Dept:          q1Dept,
            q1DeptEtc:       q1DeptEtc,
            q2Job:           q2Job,
            q2JobEtc:        q2JobEtc,
            q3Tenure:        q3Tenure,
            q4Freq:          q4Freq,
            q5Period:        q5Period,
            q6Funcs:         q6Arr.join('|'),
            q6FuncsEtc:      q6FuncsEtc,
            q7Env:           q7Env,
            q7EnvEtc:        q7EnvEtc,
            q8Reasons:       q8Arr.join('|'),
            q8ReasonsEtc:    q8ReasonsEtc,
            q9TimeChg:       q9TimeChg,
            q9MainTask:      q9MainTask,
            q9WeeklyChg:     q9WeeklyChg,
            q101:            q10Vals.q101 || '',
            q102:            q10Vals.q102 || '',
            q103:            q10Vals.q103 || '',
            q104:            q10Vals.q104 || '',
            q105:            q10Vals.q105 || '',
            q106:            q10Vals.q106 || '',
            q11BeforeTxt:    q11BeforeTxt,
            q11ChangeTxt:    q11ChangeTxt,
            q121:            q12Vals.q121 || '',
            q122:            q12Vals.q122 || '',
            q123:            q12Vals.q123 || '',
            q124:            q12Vals.q124 || '',
            q12ImproveTxt:   q12ImproveTxt,
            q13Satisfaction: q13Satisfaction,
            q14Pains:        q14Arr.join('|'),
            q14PainsEtc:     q14PainsEtc,
            q15Priority:     q15Priority,
            q15PriorityEtc:  q15PriorityEtc,
            q16AddFuncTxt:   textVal('#q16AddFuncTxt'),
            q16TargetMenu:   q16TargetMenu,
            q16FollowupYn:   q16FollowupYn,
            qAiRagFuncs:     qAiRagArr.join('|'),
            qAiRagFuncsEtc:  qAiRagFuncsEtc,
            qAiEmbedDocs:    qAiEmbedArr.join('|'),
            qAiEmbedDocsEtc: qAiEmbedDocsEtc,
            qAiNewSvcTxt:    qAiNewSvcTxt,
            qAiConcernTxt:   qAiConcernTxt,
            q17FreeTxt:      textVal('#q17FreeTxt')
        };

        // Tibero VARCHAR2(BYTE) 한도 사전 점검 (한글 3바이트 / 이모지 4바이트 기준)
        var byteChecks = [
            { key: 'q1DeptEtc',       sel: '#q1DeptEtc',       label: 'Q1 [기타] 소속 부서',         max: 200 },
            { key: 'q2JobEtc',        sel: '#q2JobEtc',        label: 'Q2 [기타] 주요 직무',         max: 200 },
            { key: 'q6FuncsEtc',      sel: '#q6FuncsEtc',      label: 'Q6 [기타] 활용 기능',         max: 300 },
            { key: 'q7EnvEtc',        sel: '#q7EnvEtc',        label: 'Q7 [기타] 사용 환경',         max: 200 },
            { key: 'q8ReasonsEtc',    sel: '#q8ReasonsEtc',    label: 'Q8 [기타] 미사용 사유',       max: 300 },
            { key: 'q9MainTask',      sel: '#q9MainTask',      label: 'Q9-1 대표 변화 업무명',       max: 300 },
            { key: 'q11BeforeTxt',    sel: '#q11BeforeTxt',    label: 'Q11 시스템 사용 전 업무 방식', max: 2000 },
            { key: 'q11ChangeTxt',    sel: '#q11ChangeTxt',    label: 'Q11 시스템 사용 후 달라진 점', max: 2000 },
            { key: 'q12ImproveTxt',   sel: '#q12ImproveTxt',   label: 'Q12 개선 요청 의견',          max: 2000 },
            { key: 'q14PainsEtc',     sel: '#q14PainsEtc',     label: 'Q14 [기타] 불편 사항',        max: 300 },
            { key: 'q15PriorityEtc',  sel: '#q15PriorityEtc',  label: 'Q15 [기타] 우선 개선',        max: 300 },
            { key: 'q16AddFuncTxt',   sel: '#q16AddFuncTxt',   label: 'Q16 추가 희망 기능',          max: 2000 },
            { key: 'q16TargetMenu',   sel: '#q16TargetMenu',   label: 'Q16-1 개선 시급 메뉴/화면명', max: 300 },
            { key: 'q17FreeTxt',      sel: '#q17FreeTxt',      label: '자유 의견',                   max: 2000 }
        ];
        if (includeAi) {
            byteChecks.push(
                { key: 'qAiRagFuncsEtc',  sel: '#qAiRagFuncsEtc',  label: 'Q17 [기타] RAG 희망 기능', max: 300 },
                { key: 'qAiEmbedDocsEtc', sel: '#qAiEmbedDocsEtc', label: 'Q18 [기타] 임베딩 자료',   max: 300 },
                { key: 'qAiNewSvcTxt',    sel: '#qAiNewSvcTxt',    label: 'Q19 추가 AI 서비스 의견',  max: 2000 },
                { key: 'qAiConcernTxt',   sel: '#qAiConcernTxt',   label: 'Q20 AI 우려·요청 의견',    max: 2000 }
            );
        }
        for (var bc = 0; bc < byteChecks.length; bc++) {
            var chk = byteChecks[bc];
            var bLen = SV01Common.getUtf8Bytes(payload[chk.key]);
            if (bLen > chk.max) {
                return fail(
                    chk.label + ' 입력 길이가 허용 한도(한글 약 ' + Math.floor(chk.max / 3) + '자 / ' + chk.max + '바이트)를 초과했습니다. (현재 ' + bLen + '바이트)',
                    chk.sel
                );
            }
        }

        return { ok: true, payload: payload };
    };

    /**
     * 줄바꿈 구분 텍스트 -> 배열 변환
     */
    SV01Common.splitLines = function (text) {
        var list = [];
        if (!text) return list;
        var arr = String(text).replace(/\r\n/g, '\n').replace(/\r/g, '\n').split('\n');
        for (var i = 0; i < arr.length; i++) {
            var t = $.trim(arr[i]);
            if (t && $.inArray(t, list) < 0) {
                list.push(t);
            }
        }
        return list;
    };

    /**
     * 오프라인 설문지 A4 출력 (숨김 iframe 인쇄 - 팝업 차단 영향 없음)
     */
    SV01Common.printSurveySheet = function (surveyInfo, deptOptions, jobOptions, funcOptions) {
        if (!surveyInfo) {
            alert('출력할 설문 정보가 없습니다.');
            return;
        }

        var isAnon = surveyInfo.anonYn === 'Y';
        var includeAi = surveyInfo.aiSecYn === 'Y';
        var esc = SV01Common.escHtml;
        var sysNm = surveyInfo.systemNm || 'GBS ERP';
        var title = surveyInfo.surveyTitle || (sysNm + ' 활용 현황 및 업무 개선 효과 설문조사');
        var purpose = surveyInfo.surveyPurpose || '';
        var deptTeam = surveyInfo.deptTeamNm || '담당 부서';
        var scope = surveyInfo.targetScope || '전 임직원';
        var anonPolicy = surveyInfo.anonPolicy || (isAnon
            ? '익명 분리 저장 방식으로 진행됩니다.'
            : '기명(실명) 설문 방식으로 진행됩니다.');
        var estTime = surveyInfo.estTimeTxt || '약 5~10분 내외';
        var contact = surveyInfo.contactInfo || '시스템 담당자';
        var legacyNm = surveyInfo.legacyWorkMethod || '기존 업무 처리 방식';
        var targetWork = surveyInfo.targetWorkNm || '담당 업무';

        var depts = (deptOptions && deptOptions.length) ? deptOptions : SV01Common.splitLines(surveyInfo.deptOptText);
        var jobs = (jobOptions && jobOptions.length) ? jobOptions : SV01Common.splitLines(surveyInfo.jobOptText);
        var funcs = (funcOptions && funcOptions.length) ? funcOptions : SV01Common.splitLines(surveyInfo.funcOptText);

        function renderOpts(list, symbol, cols, hasEtc, hasNoResp) {
            var cls = cols === 3 ? 'p-opts-3' : (cols === 2 ? 'p-opts-2' : 'p-opts-1');
            var h = '<div class="' + cls + '">';
            for (var i = 0; i < list.length; i++) {
                var lbl = typeof list[i] === 'string' ? list[i] : list[i].label;
                if (typeof list[i] !== 'string' && list[i].code === 'ETC') {
                    h += '<div class="p-opt">' + symbol + ' 기타 ( <span class="p-blank"></span> )</div>';
                } else {
                    h += '<div class="p-opt">' + symbol + ' ' + esc(lbl) + '</div>';
                }
            }
            if (hasEtc) {
                h += '<div class="p-opt">' + symbol + ' 기타 ( <span class="p-blank"></span> )</div>';
            }
            if (hasNoResp) {
                h += '<div class="p-opt">' + symbol + ' 응답하지 않음</div>';
            }
            h += '</div>';
            return h;
        }

        function renderMatrix(items, scales) {
            var h = '<table class="p-tbl"><thead><tr>' +
                '<th style="width:44px;">번호</th><th>평가 항목</th>';
            for (var s = 0; s < scales.length; s++) {
                h += '<th style="width:58px;">' + esc(scales[s].shortLabel) + '</th>';
            }
            h += '</tr></thead><tbody>';
            for (var i = 0; i < items.length; i++) {
                h += '<tr><td class="c b">' + esc(items[i].no) + '</td>' +
                    '<td class="l">' + esc(items[i].label) + '</td>';
                for (var j = 0; j < scales.length; j++) {
                    h += '<td class="c" style="font-size:12px;">○</td>';
                }
                h += '</tr>';
            }
            h += '</tbody></table>';
            return h;
        }

        var q8List = [];
        for (var r = 0; r < SV01Common.REASON_OPTIONS.length; r++) {
            var ro = SV01Common.REASON_OPTIONS[r];
            q8List.push({ code: ro.code, label: ro.label.replace('{LEGACY}', legacyNm) });
        }

        var namedInfoBox = isAnon ? '' :
            '<div class="p-q" style="background:#f8fafd; padding:6px 8px; border:1px solid #cfdbe9; margin-bottom:7px;">' +
                '<strong>응답자 정보:</strong> &nbsp; 소속 부서: <span class="p-blank" style="width:120px;"></span>' +
                ' &nbsp;&nbsp; 성명: <span class="p-blank" style="width:90px;"></span>' +
                ' &nbsp;&nbsp; 직급: <span class="p-blank" style="width:70px;"></span>' +
            '</div>';

        var q16FollowupHtml = isAnon ? '' :
            '<div class="p-q"><div class="p-qt">Q16-1. 개선·확인이 시급한 특정 ERP 메뉴/화면명 및 전산실 후속 협의 의향을 알려주세요. (필수)</div>' +
                '<div style="font-size:8.6pt; margin-bottom:4px;">• 개선·확인이 시급한 메뉴/화면명(선택): <span class="p-blank" style="width:280px;"></span></div>' +
                renderOpts(SV01Common.FOLLOWUP_OPTIONS, '○', 1, false, false) + '</div>';

        var aiSecHtml = !includeAi ? '' :
            '<div class="p-sec">6. 생성형 AI · RAG 챗봇 서비스 수요 조사 <span class="p-sec-sub">(전 직원 공통 응답)</span></div>' +
            '<div class="p-ai-note">' +
                '<div>현재 사내 <strong>생성형 AI RAG 챗봇 통합테스트 및 사내 자료 임베딩</strong>을 진행하고 있습니다. 현업에서 바라는 기능과 추가 생성형 AI 서비스 아이디어를 자유롭게 제안해 주세요.</div>' +
                '<div style="margin-top:4px; padding-top:4px; border-top:1px dotted #c8d4e3; font-size:8.1pt; color:#243b6b;">' +
                    '<strong>※ 생성형 AI RAG 챗봇이란?</strong> 질문하면 대화하듯 답변하는 인공지능(생성형 AI)에 <strong>우리 회사 사내 문서·규정·매뉴얼·업무 이력을 먼저 찾아 참고한 뒤 답변하는 기술(RAG: 검색 증강 생성)</strong>을 결합한 사내 전용 AI 비서입니다. (<strong>임베딩</strong>: AI가 사내 자료를 빠르게 검색·이해하도록 사내 지식 저장소에 미리 등록하는 작업)' +
                '</div>' +
            '</div>' +
            '<div class="p-q"><div class="p-qt">Q17. 구축 중인 생성형 AI RAG 챗봇에서 가장 기대하거나 우선적으로 바라는 기능은 무엇입니까? (최대 3개 선택)</div>' +
                renderOpts(SV01Common.AI_RAG_FUNC_OPTIONS, '□', 1, false, false) + '</div>' +
            '<div class="p-q"><div class="p-qt">Q18. RAG 챗봇에 우선적으로 임베딩(학습·연동)되어 검색·질의가 가능했으면 하는 사내 자료를 모두 선택해 주세요. (복수 선택)</div>' +
                renderOpts(SV01Common.AI_EMBED_DOC_OPTIONS, '□', 2, false, false) + '</div>' +
            '<div class="p-q"><div class="p-qt">Q19. RAG 챗봇 외에 향후 생성형 AI로 추가 구현되었으면 하는 업무 서비스나 자동화 아이디어가 있다면 구체적으로 적어 주세요. (선택)</div>' +
                '<div class="p-write-box"></div></div>' +
            '<div class="p-q"><div class="p-qt">Q20. 사내 생성형 AI 서비스 운영 시 우려되는 사항이나 반드시 반영해 주었으면 하는 점(정확도·출처 표기·보안·권한 등)이 있다면 적어 주세요. (선택)</div>' +
                '<div class="p-write-box"></div></div>';

        var freeSecNo = includeAi ? '7' : '6';
        var freeQNo = includeAi ? 'Q21' : 'Q17';
        var freeQSubject = includeAi ? (esc(sysNm) + ' 및 생성형 AI 서비스') : esc(sysNm);
        var noticeExtra = includeAi ? ' 및 생성형 AI 서비스 수요' : '';
        var privacyTitle = isAnon ? '익명성 및 개인정보:' : '기명(실명) 및 개인정보:';
        var sec1Sub = isAnon ? '(선택 응답 — 원치 않을 경우 \'응답하지 않음\' 표시)' : '';
        var tenureOptsForPrint = SV01Common.getTenureOptions(isAnon);
        var periodTxt = SV01Common.formatPeriodText(surveyInfo.startDt, surveyInfo.endDt);
        var periodLiHtml = periodTxt ? ('<li><strong>설문 기간:</strong> ' + esc(periodTxt) + '</li>') : '';

        var bodyHtml =
            '<table class="p-page-wrap">' +
            '<thead><tr><td class="p-page-space"><div class="p-space-top">&nbsp;</div></td></tr></thead>' +
            '<tfoot><tr><td class="p-page-space"><div class="p-space-bot">&nbsp;</div></td></tr></tfoot>' +
            '<tbody><tr><td class="p-page-body">' +
            '<div class="p-doc">' +
                '<div class="p-header">' +
                    '<div class="p-title">' + esc(title) + '</div>' +
                    '<div class="p-purpose">' + esc(purpose) + '</div>' +
                '</div>' +
                '<div class="p-notice">' +
                    '<div>안녕하세요. <strong>' + esc(deptTeam) + '</strong>입니다. 본 설문은 <strong>' + esc(SV01Common.formatTargetAudience(scope)) + '</strong>의 실제 사용 경험을 바탕으로 <strong>' + esc(sysNm) + '</strong>의 활용 현황과 개선 필요 사항' + noticeExtra + '을 파악하기 위한 조사입니다.</div>' +
                    '<ul>' +
                        periodLiHtml +
                        '<li><strong>설문 목적:</strong> 시스템의 개선과 업무 환경 지원 기초자료로 활용되고, 평가목적으로 사용되지 않습니다.<br>부서·직무별 구체적인 업무 변화 파악 및 개선 요청 후속 확인 용도로 활용합니다.</li>' +
                        (isAnon ? ('<li><strong>' + privacyTitle + '</strong> ' + esc(anonPolicy) + '</li>') : '') +
                        '<li><strong>소요 시간:</strong> ' + esc(estTime) + ' &nbsp;|&nbsp; <strong>문의처:</strong> ' + esc(contact) + '</li>' +
                    '</ul>' +
                    '<div class="p-notice-foot">※ 시스템을 자주 사용하지 않으시는 분의 의견도 개선에 매우 중요합니다. 솔직하게 응답해 주시기 바랍니다.</div>' +
                '</div>' +

                '<div class="p-sec">1. 응답자 기본 정보 <span class="p-sec-sub">' + sec1Sub + '</span></div>' +
                namedInfoBox +
                '<div class="p-q"><div class="p-qt">Q3. 현재 회사(또는 현 직무)에서의 근속 기간을 선택해 주세요. (단일 선택)</div>' +
                    renderOpts(tenureOptsForPrint, '○', 3, false, false) + '</div>' +

                '<div class="p-sec">2. 시스템 사용 현황</div>' +
                '<div class="p-q"><div class="p-qt">Q4. 최근 1개월 기준으로 ' + esc(sysNm) + '을(를) 얼마나 자주 사용하십니까? (단일 선택)</div>' +
                    renderOpts(SV01Common.FREQ_OPTIONS, '○', 2, false, false) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q5. ' + esc(sysNm) + '을(를) 실제 업무에 사용해 온 기간은 어느 정도입니까? (단일 선택)</div>' +
                    renderOpts(SV01Common.PERIOD_OPTIONS, '○', 3, false, false) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q6. ' + esc(sysNm) + '에서 주로 활용하는 업무 또는 기능을 모두 선택해 주세요. (복수 선택)</div>' +
                    renderOpts(funcs, '□', 2, true, false) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q7. ' + esc(sysNm) + '을(를) 주로 어떤 환경에서 사용하십니까? (단일 선택)</div>' +
                    renderOpts(SV01Common.ENV_OPTIONS, '○', 2, false, false) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q8. (Q4에서 \'월 1~3회\', \'거의 사용하지 않음\', \'전혀 사용하지 않음\' 선택자만 응답) 사용하지 않거나 적게 사용하는 이유는 무엇입니까? (복수 선택)</div>' +
                    renderOpts(q8List, '□', 1, false, false) +
                    '<div class="p-skip">※ Q4에서 \'전혀 사용하지 않음\'을 선택하신 분은 Q9~Q15를 건너뛰고 <strong>Q16</strong>으로 이동해 주세요.</div></div>' +

                '<div class="p-sec">3. 업무 변화 및 효과 <span class="p-sec-sub">(시스템 사용 전: ' + esc(legacyNm) + '과 비교)</span></div>' +
                '<div class="p-q"><div class="p-qt">Q9. ' + esc(targetWork) + '을(를) 처리하는 데 걸리는 시간은 시스템 사용 전과 비교해 어떻게 달라졌습니까? (단일 선택)</div>' +
                    renderOpts(SV01Common.TIME_CHG_OPTIONS, '○', 2, false, false) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q9-1. 시스템 사용 전후로 가장 변화가 컸던 대표 업무 1가지와 주간 소요 시간 변화를 선택해 주세요.</div>' +
                    '<div style="font-size:8.6pt; margin-bottom:4px;">• 대표 변화 업무명(선택): <span class="p-blank" style="width:280px;"></span></div>' +
                    renderOpts(SV01Common.WEEKLY_CHG_OPTIONS, '○', 2, false, false) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q10. 시스템 사용 전과 비교했을 때, 아래 각 항목의 변화 정도를 선택해 주세요.</div>' +
                    '<div class="p-scale-hint">척도: 1=매우 악화 / 2=다소 악화 / 3=변화 없음 / 4=다소 개선 / 5=매우 개선 / 해당 없음=시스템 사용 전 경험 없음·업무 무관</div>' +
                    renderMatrix(SV01Common.Q10_ITEMS, SV01Common.Q10_SCALES) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q11. ' + esc(sysNm) + ' 사용 전후로 업무 방식이나 소요 시간에서 가장 뚜렷하게 달라진 구체 사례를 적어 주세요. (선택)</div>' +
                    '<div style="font-size:8.4pt; font-weight:700; color:#334; margin-top:3px;">① 시스템 사용 전 (Before — 기존 업무 처리 방식)</div><div class="p-write-box" style="height:40px;"></div>' +
                    '<div style="font-size:8.4pt; font-weight:700; color:#1f3366; margin-top:4px;">② 시스템 사용 후 (After — 달라진 점·개선/불편 사항)</div><div class="p-write-box" style="height:40px;"></div></div>' +

                '<div class="p-sec">4. 사용성 및 만족도</div>' +
                '<div class="p-q"><div class="p-qt">Q12. 현재 ' + esc(sysNm) + '의 사용 환경에 대해 어느 정도 동의하십니까?</div>' +
                    '<div class="p-scale-hint">척도: 1=전혀 그렇지 않다 / 2=그렇지 않다 / 3=보통이다 / 4=그렇다 / 5=매우 그렇다 / 해당 없음</div>' +
                    renderMatrix(SV01Common.Q12_ITEMS, SV01Common.Q12_SCALES) +
                    '<div class="p-skip" style="margin-top:5px;">※ Q12에서 <strong>1점(전혀 아님)</strong> 또는 <strong>2점(그렇지 않음)</strong>을 선택하신 경우, 아래에 구체적인 개선 요청 의견을 반드시 작성해 주세요.</div>' +
                    '<div class="p-write-box"></div></div>' +
                '<div class="p-q"><div class="p-qt">Q13. ' + esc(sysNm) + '에 대한 전반적인 만족도는 어느 정도입니까? (단일 선택)</div>' +
                    '<div class="p-opts-5">' +
                    '<div class="p-opt">○ 매우 불만족(1)</div><div class="p-opt">○ 불만족(2)</div><div class="p-opt">○ 보통(3)</div><div class="p-opt">○ 만족(4)</div><div class="p-opt">○ 매우 만족(5)</div>' +
                    '</div></div>' +

                '<div class="p-sec">5. 불편 사항과 개선 요구</div>' +
                '<div class="p-q"><div class="p-qt">Q14. ' + esc(sysNm) + ' 사용 중 겪는 가장 큰 불편 사항은 무엇입니까? (최대 2개 선택)</div>' +
                    renderOpts(SV01Common.PAIN_OPTIONS, '□', 2, false, false) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q15. 향후 ' + esc(sysNm) + ' 개선 시 가장 우선적으로 추진해야 할 항목을 선택해 주세요. (단일 선택)</div>' +
                    renderOpts(SV01Common.PRIORITY_OPTIONS, '○', 2, false, false) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q16. 현재 수작업이나 별도 도구로 처리하고 있어, 향후 ' + esc(sysNm) + '에 추가로 반영되면 좋을 업무나 기능이 있다면 적어 주세요. (선택)</div>' +
                    '<div class="p-write-box"></div></div>' +
                q16FollowupHtml +
                aiSecHtml +

                '<div class="p-sec">' + freeSecNo + '. 자유 의견</div>' +
                '<div class="p-q"><div class="p-qt">' + freeQNo + '. 위 문항 외에 ' + freeQSubject + ' 운영·개선과 관련하여 제안하거나 공유하고 싶은 의견이 있다면 자유롭게 작성해 주세요. (선택)</div>' +
                    '<div class="p-write-box"></div></div>' +

                '<div class="p-footer">소중한 의견에 감사드립니다. (' + esc(surveyInfo.surveyId || '') + ' · ' + esc(sysNm) + ')</div>' +
            '</div>' +
            '</td></tr></tbody></table>';

        var printCss =
            '@page { size: A4 portrait; margin: 0; }' +
            '* { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }' +
            'html, body { margin: 0; padding: 0; width: 100%; font-family: "Malgun Gothic", "Noto Sans KR", Dotum, sans-serif; font-size: 9.2pt; line-height: 1.42; color: #111; background: #fff; }' +
            '.p-page-wrap { width: 100%; border-collapse: collapse; border: none; }' +
            '.p-page-wrap > thead { display: table-header-group; }' +
            '.p-page-wrap > tfoot { display: table-footer-group; }' +
            '.p-page-wrap td.p-page-space { padding: 0; border: none; }' +
            '.p-space-top { height: 15mm; line-height: 15mm; font-size: 1pt; color: transparent; }' +
            '.p-space-bot { height: 5mm; line-height: 5mm; font-size: 1pt; color: transparent; }' +
            '.p-page-wrap > tbody > tr > td.p-page-body { padding: 0 10mm; border: none; vertical-align: top; }' +
            '.p-doc { width: 100%; }' +
            '.p-header { border: 1.5px solid #223b74; border-top: 4px solid #223b74; padding: 9px 12px; margin-bottom: 8px; }' +
            '.p-title { font-size: 14pt; font-weight: 700; color: #1a2f5e; margin-bottom: 4px; text-align: center; }' +
            '.p-purpose { font-size: 8.8pt; color: #333; line-height: 1.45; }' +
            '.p-notice { background: #f5f8fc; border: 1px solid #c9d7ea; padding: 7px 11px; margin-bottom: 10px; font-size: 8.5pt; line-height: 1.45; }' +
            '.p-notice ul { margin: 4px 0 4px 16px; padding: 0; }' +
            '.p-notice li { margin-bottom: 2px; }' +
            '.p-notice-foot { margin-top: 3px; font-weight: 700; color: #1f3366; }' +
            '.p-sec { background: #eef3fa; border-left: 4px solid #223b74; border-top: 1px solid #cfdbe9; border-bottom: 1px solid #cfdbe9; padding: 4px 9px; font-size: 10pt; font-weight: 700; color: #1a2f5e; margin: 10px 0 6px 0; break-after: avoid; page-break-after: avoid; }' +
            '.p-sec-sub { font-size: 8.3pt; font-weight: 400; color: #555; margin-left: 4px; }' +
            '.p-ai-note { font-size: 8.5pt; color: #333; background: #fafbfd; border: 1px dashed #c8d4e3; padding: 5px 8px; margin-bottom: 6px; }' +
            '.p-q { margin-bottom: 8px; padding-bottom: 6px; border-bottom: 1px dotted #d7dde6; break-inside: avoid; page-break-inside: avoid; }' +
            '.p-qt { font-size: 9.2pt; font-weight: 700; color: #111; margin-bottom: 4px; }' +
            '.p-opts-1 { display: block; }' +
            '.p-opts-2 { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 2px 10px; }' +
            '.p-opts-3 { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 2px 8px; }' +
            '.p-opts-5 { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 4px; }' +
            '.p-opt { font-size: 8.7pt; padding: 1px 0; }' +
            '.p-blank { display: inline-block; width: 110px; border-bottom: 1px solid #555; height: 10px; vertical-align: baseline; }' +
            '.p-skip { margin-top: 4px; font-size: 8.3pt; color: #6b4c00; background: #fff9e8; border: 1px solid #ecd490; padding: 3px 7px; }' +
            '.p-scale-hint { font-size: 8pt; color: #555; margin-bottom: 3px; }' +
            '.p-tbl { width: 100%; border-collapse: collapse; font-size: 8.4pt; margin-top: 2px; }' +
            '.p-tbl th, .p-tbl td { border: 1px solid #aeb9c9; padding: 4px 5px; vertical-align: middle; }' +
            '.p-tbl thead th { background: #f0f4fa; color: #1f3366; font-weight: 700; text-align: center; font-size: 8pt; }' +
            '.p-tbl td.c { text-align: center; } .p-tbl td.l { text-align: left; } .p-tbl td.b { font-weight: 700; }' +
            '.p-write-box { width: 100%; height: 54px; border: 1px solid #b5c0d0; border-radius: 2px; margin-top: 3px; background: #fff; }' +
            '.p-footer { margin-top: 10px; text-align: center; font-size: 8.5pt; color: #555; border-top: 1px solid #cfd8e5; padding-top: 6px; }';

        var fullHtml = '<!DOCTYPE html><html lang="ko"><head><meta charset="utf-8"><title>' + esc(title) + '</title>' +
            '<style>' + printCss + '</style></head><body>' + bodyHtml + '</body></html>';

        openPrintFrame(fullHtml);
    };

    /**
     * 숨김 iframe 공용 인쇄 헬퍼 (팝업 차단 무관)
     */
    function openPrintFrame(fullHtml) {
        $('#sv01PrintFrame').remove();
        var iframe = document.createElement('iframe');
        iframe.id = 'sv01PrintFrame';
        iframe.style.position = 'fixed';
        iframe.style.right = '0';
        iframe.style.bottom = '0';
        iframe.style.width = '0';
        iframe.style.height = '0';
        iframe.style.border = '0';
        document.body.appendChild(iframe);

        var doc = iframe.contentWindow.document;
        doc.open();
        doc.write(fullHtml);
        doc.close();

        setTimeout(function () {
            iframe.contentWindow.focus();
            iframe.contentWindow.print();
        }, 250);
    }

    function formatNowYmdHm() {
        var d = new Date();
        function pad(n) { return n < 10 ? ('0' + n) : String(n); }
        return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()) +
            ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes());
    }

    /**
     * 결과 통계표 A4 세로 출력 (SV0102M01 탭 1 기준)
     */
    SV01Common.printAnalyticsReport = function (analyticsData, filterSummary) {
        if (!analyticsData || !analyticsData.surveyInfo) {
            alert('출력할 결과 통계 데이터가 없습니다.');
            return;
        }
        var esc = SV01Common.escHtml;
        var info = analyticsData.surveyInfo || {};
        var sum = analyticsData.summary || {};
        var isAnon = info.anonYn === 'Y';
        var includeAi = info.aiSecYn === 'Y';
        var sysNm = info.systemNm || 'GBS ERP';
        var legacyNm = info.legacyWorkMethod || '기존 방식';
        var title = (info.surveyTitle || (sysNm + ' 설문조사')) + ' — 결과 통계표';
        var periodTxt = SV01Common.formatPeriodText(info.startDt, info.endDt) || '미지정';
        var printedAt = formatNowYmdHm();

        function fmtZeroNum(val, suffix) {
            var n = Number(val || 0);
            return n === 0 ? '' : (n + (suffix || ''));
        }
        function fmtZeroDec(val, digits, suffix) {
            var n = Number(val || 0);
            return n === 0 ? '' : (n.toFixed(digits) + (suffix || ''));
        }
        function fmtZeroCntRate(cnt, rate, unit) {
            var c = Number(cnt || 0);
            return c === 0 ? '' : (c + (unit || '') + ' (' + Number(rate || 0).toFixed(1) + '%)');
        }

        function renderFreqCard(cardTitle, list, labelGroup, subHint) {
            var rowsHtml = '';
            if (!list || list.length === 0) {
                rowsHtml = '<tr><td colspan="4" class="c" style="color:#888;">응답 데이터가 없습니다.</td></tr>';
            } else {
                for (var i = 0; i < list.length; i++) {
                    var it = list[i];
                    var lbl = labelGroup ? SV01Common.labelOf(labelGroup, it.code, legacyNm) : SV01Common.labelOf('', it.code, legacyNm);
                    var rate = Number(it.rate || 0);
                    rowsHtml += '<tr>' +
                        '<td class="l">' + esc(lbl) + '</td>' +
                        '<td class="r">' + fmtZeroNum(it.count) + '</td>' +
                        '<td class="r">' + fmtZeroDec(rate, 1, '%') + '</td>' +
                        '<td>' + (rate > 0 ? '<div class="pr-bar-w"><div class="pr-bar-f" style="width:' + Math.min(100, rate) + '%;"></div></div>' : '') + '</td>' +
                        '</tr>';
                }
            }
            return '<div class="pr-card">' +
                '<div class="pr-card-head"><span>' + esc(cardTitle) + '</span>' + (subHint ? '<span class="pr-sub">' + esc(subHint) + '</span>' : '') + '</div>' +
                '<table class="pr-tbl"><thead><tr><th>항목</th><th style="width:48px;">건수</th><th style="width:56px;">비율</th><th style="width:92px;">분포</th></tr></thead>' +
                '<tbody>' + rowsHtml + '</tbody></table></div>';
        }

        function renderQ9Card(cardTitle, list, labelGroup) {
            var rowsHtml = '';
            if (!list || list.length === 0) {
                rowsHtml = '<tr><td colspan="5" class="c" style="color:#888;">응답 데이터가 없습니다.</td></tr>';
            } else {
                for (var i = 0; i < list.length; i++) {
                    var it = list[i];
                    var lbl = SV01Common.labelOf(labelGroup, it.code);
                    var validRate = it.validRate != null ? Number(it.validRate) : null;
                    rowsHtml += '<tr>' +
                        '<td class="l">' + esc(lbl) + '</td>' +
                        '<td class="r">' + fmtZeroNum(it.count) + '</td>' +
                        '<td class="r">' + fmtZeroDec(it.totalRate, 1, '%') + '</td>' +
                        '<td class="r">' + (validRate != null ? fmtZeroDec(validRate, 1, '%') : '<span style="color:#888;">모수 제외</span>') + '</td>' +
                        '<td>' + (validRate != null ? (validRate > 0 ? '<div class="pr-bar-w"><div class="pr-bar-f pr-bar-pos" style="width:' + Math.min(100, validRate) + '%;"></div></div>' : '') : '<span style="color:#888;">-</span>') + '</td>' +
                        '</tr>';
                }
            }
            return '<div class="pr-card pr-full">' +
                '<div class="pr-card-head"><span>' + esc(cardTitle) + '</span><span class="pr-sub">\'비교 불가\' 분리 및 유효 비율 병기</span></div>' +
                '<table class="pr-tbl"><thead><tr><th>응답 구간</th><th style="width:52px;">건수</th><th style="width:72px;">전체 대비</th><th style="width:78px;">유효 비율</th><th style="width:120px;">유효 분포</th></tr></thead>' +
                '<tbody>' + rowsHtml + '</tbody></table></div>';
        }

        function renderScaleCard(cardTitle, list, groupKey) {
            var rowsHtml = '';
            if (!list || list.length === 0) {
                rowsHtml = '<tr><td colspan="8" class="c" style="color:#888;">응답 데이터가 없습니다.</td></tr>';
            } else {
                for (var i = 0; i < list.length; i++) {
                    var s = list[i];
                    var lbl = SV01Common.labelOf(groupKey, s.key);
                    rowsHtml += '<tr>' +
                        '<td class="l">' + esc(lbl) + '</td>' +
                        '<td class="r">' + fmtZeroNum(s.validCnt) + '</td>' +
                        '<td class="r">' + fmtZeroNum(s.naCnt) + '</td>' +
                        '<td class="r b">' + fmtZeroDec(s.avg, 2) + '</td>' +
                        '<td class="r">' + fmtZeroDec(s.stdDev, 2) + '</td>' +
                        '<td class="r" style="color:#b52b27;">' + fmtZeroCntRate(s.negCnt, s.negRate) + '</td>' +
                        '<td class="r">' + fmtZeroCntRate(s.midCnt, s.midRate) + '</td>' +
                        '<td class="r" style="color:#1a7f37; font-weight:700;">' + fmtZeroCntRate(s.posCnt, s.posRate) + '</td>' +
                        '</tr>';
                }
            }
            return '<div class="pr-card pr-full">' +
                '<div class="pr-card-head"><span>' + esc(cardTitle) + '</span><span class="pr-sub">5점 척도 · 해당 없음 분리</span></div>' +
                '<table class="pr-tbl"><thead><tr><th>평가 항목</th><th style="width:42px;">유효</th><th style="width:46px;">해당없음</th>' +
                '<th style="width:48px;">평균</th><th style="width:50px;">표준편차</th>' +
                '<th style="width:76px;">부정(1~2)</th><th style="width:70px;">중립(3)</th><th style="width:76px;">긍정(4~5)</th></tr></thead>' +
                '<tbody>' + rowsHtml + '</tbody></table></div>';
        }

        function renderCrossCard(cross) {
            var c = cross || {};
            var coreCnt = c.coreCnt || 0;
            var interCnt = c.intermittentCnt || 0;
            var coreList = c.corePainList || [];
            var interList = c.intermittentPainList || [];
            var interMap = {};
            for (var i = 0; i < interList.length; i++) interMap[interList[i].code] = interList[i];

            var rowsHtml = '';
            for (var j = 0; j < coreList.length; j++) {
                var item = coreList[j];
                var it = interMap[item.code] || { count: 0, rate: 0 };
                rowsHtml += '<tr>' +
                    '<td class="l">' + esc(SV01Common.labelOf('pain', item.code)) + '</td>' +
                    '<td class="r">' + fmtZeroCntRate(item.count, item.rate, '건') + '</td>' +
                    '<td class="r">' + fmtZeroCntRate(it.count, it.rate, '건') + '</td>' +
                    '</tr>';
            }
            if (!rowsHtml) {
                rowsHtml = '<tr><td colspan="3" class="c" style="color:#888;">응답 데이터가 없습니다.</td></tr>';
            }
            var sub = '핵심(주1회↑): ' + coreCnt + '명 (만족도 ' + Number(c.coreSatAvg || 0).toFixed(2) + '점) | 간헐: ' + interCnt + '명 (만족도 ' + Number(c.intermittentSatAvg || 0).toFixed(2) + '점)';
            return '<div class="pr-card pr-full">' +
                '<div class="pr-card-head"><span>[교차분석] 사용 빈도별 만족도 및 Q14 불편 사항 비교</span><span class="pr-sub">' + esc(sub) + '</span></div>' +
                '<table class="pr-tbl"><thead><tr><th>Q14 불편 사항 항목</th><th style="width:115px;">핵심 사용자 (' + coreCnt + '명)</th><th style="width:115px;">간헐적 사용자 (' + interCnt + '명)</th></tr></thead>' +
                '<tbody>' + rowsHtml + '</tbody></table></div>';
        }

        var targetSub = (sum.targetCnt && Number(sum.targetCnt) > 0)
            ? ('대상 ' + sum.targetCnt + '명 중 ' + (sum.totalParticipateCnt || 0) + '명 참여 (' + Number(sum.targetResponseRate || 0).toFixed(1) + '%)')
            : ('전체 참여 이력 ' + (sum.totalParticipateCnt || 0) + '명');

        var cardsHtml =
            renderFreqCard('Q1. 소속 부서 분포', analyticsData.q1DeptList, null) +
            renderFreqCard('Q3. 근속 기간 분포', analyticsData.q3TenureList, 'tenure') +
            renderFreqCard('Q4. 최근 1개월 사용 빈도', analyticsData.q4FreqList, 'freq') +
            renderFreqCard('Q5. 실제 업무 사용 기간', analyticsData.q5PeriodList, 'period', '사용자 기준') +
            renderFreqCard('Q6. 주로 활용하는 업무/기능 (복수)', analyticsData.q6FuncList, null) +
            renderFreqCard('Q7. 주 사용 환경', analyticsData.q7EnvList, 'env', '사용자 기준') +
            renderFreqCard('Q8. 미사용·저빈도 사유 (복수)', analyticsData.q8ReasonList, 'reason') +
            renderFreqCard('Q13. 전반적 만족도 분포', analyticsData.q13DistList, 'sat') +
            renderQ9Card('Q9. 업무 처리 소요 시간 변화 (시스템 사용 전 대비)', analyticsData.q9TimeList, 'timeChg') +
            renderQ9Card('Q9-1. 대표 업무 주간 소요 시간 변화 (시스템 사용 전후)', analyticsData.q9WeeklyList, 'weeklyChg') +
            renderScaleCard('Q10. 업무 변화 및 효과', analyticsData.q10Stats, 'q10') +
            renderScaleCard('Q12. 사용성 및 지원 수준', analyticsData.q12Stats, 'q12') +
            renderFreqCard('Q14. 가장 큰 불편 사항 (최대 2개)', analyticsData.q14PainList, 'pain') +
            renderFreqCard('Q15. 향후 최우선 개선 항목', analyticsData.q15PriorityList, 'priority') +
            (!isAnon ? ('<div class="pr-full">' + renderFreqCard('Q16-1. 전산실 후속 협의(면담·화면 확인) 의향', analyticsData.q16FollowupList, 'followup') + '</div>') : '') +
            (includeAi ? (renderFreqCard('Q17. 생성형 AI RAG 챗봇 희망 기능', analyticsData.qAiRagFuncList, 'aiRag') +
                          renderFreqCard('Q18. RAG 우선 임베딩 사내 자료', analyticsData.qAiEmbedDocList, 'aiEmbed')) : '') +
            renderCrossCard(analyticsData.crossAnalysis);

        function renderTextResponsesSection(rows) {
            var list = $.isArray(rows) ? rows : [];
            var sections = [];

            function collectEntries(fieldKey) {
                var out = [];
                for (var i = 0; i < list.length; i++) {
                    var r = list[i];
                    var txt = $.trim(r[fieldKey] || '');
                    if (!txt) continue;
                    var dept = $.trim(r.respDeptNm || (r.q1Dept && r.q1Dept !== 'NO_RESP' && r.q1Dept !== 'ETC' ? r.q1Dept : ''));
                    var name = $.trim(r.respUserNm || r.respUserId || '');
                    var level = $.trim(r.respLevelNm || '');
                    var who = isAnon ? '' : ((dept ? ('[' + dept + '] ') : '') + (name || '(미기록)') + (level ? (' ' + level) : ''));
                    out.push({ who: who, text: txt });
                }
                return out;
            }

            // Q11은 Before/After가 모두 있을 수 있으므로 한 행에 묶어 전후 대비가 보이도록 구성
            function collectQ11Entries() {
                var out = [];
                for (var i = 0; i < list.length; i++) {
                    var r = list[i];
                    var bef = $.trim(r.q11BeforeTxt || '');
                    var aft = $.trim(r.q11ChangeTxt || '');
                    if (!bef && !aft) continue;
                    var dept = $.trim(r.respDeptNm || (r.q1Dept && r.q1Dept !== 'NO_RESP' && r.q1Dept !== 'ETC' ? r.q1Dept : ''));
                    var name = $.trim(r.respUserNm || r.respUserId || '');
                    var level = $.trim(r.respLevelNm || '');
                    var who = isAnon ? '' : ((dept ? ('[' + dept + '] ') : '') + (name || '(미기록)') + (level ? (' ' + level) : ''));
                    var parts = [];
                    if (bef) parts.push('[사용 전] ' + bef);
                    if (aft) parts.push('[사용 후] ' + aft);
                    out.push({ who: who, text: parts.join('\n') });
                }
                return out;
            }

            var defs = [
                { title: 'Q9-1. 대표 변화 업무', entries: collectEntries('q9MainTask') },
                { title: 'Q11. 업무 방식·소요시간 변화 (사용 전 / 사용 후)', entries: collectQ11Entries() },
                { title: 'Q12. 사용성·지원 부정 응답 개선 요청 의견', entries: collectEntries('q12ImproveTxt') },
                { title: 'Q16. 추가 희망 업무·기능 (수작업/별도 도구)', entries: collectEntries('q16AddFuncTxt') }
            ];
            if (!isAnon) {
                defs.push({ title: 'Q16-1. 개선 시급 메뉴/화면', entries: collectEntries('q16TargetMenu') });
            }
            if (includeAi) {
                defs.push({ title: 'Q19. 추가 희망 AI 서비스', entries: collectEntries('qAiNewSvcTxt') });
                defs.push({ title: 'Q20. AI 도입 우려·요청 사항', entries: collectEntries('qAiConcernTxt') });
            }
            defs.push({
                title: includeAi ? 'Q21. 기타 자유 의견' : 'Q17. 기타 자유 의견',
                entries: collectEntries('q17FreeTxt')
            });

            var totalTextCnt = 0;
            for (var d = 0; d < defs.length; d++) {
                if (defs[d].entries.length > 0) {
                    totalTextCnt += defs[d].entries.length;
                    sections.push(defs[d]);
                }
            }

            if (totalTextCnt === 0) {
                return '<div class="pr-text-empty">※ 등록된 서술형 응답 내역이 없습니다.</div>';
            }

            var html = '<div class="pr-text-wrap">' +
                '<div class="pr-sec-banner">서술형 응답 결과 상세 <span class="pr-sec-cnt">(총 ' + totalTextCnt + '건)</span></div>';

            for (var s = 0; s < sections.length; s++) {
                var sec = sections[s];
                html += '<div class="pr-text-card">' +
                    '<div class="pr-card-head"><span>' + esc(sec.title) + '</span><span class="pr-sub">' + sec.entries.length + '건</span></div>' +
                    '<table class="pr-tbl pr-text-tbl"><thead><tr>' +
                    '<th style="width:34px;">No</th>' +
                    (!isAnon ? '<th style="width:130px;">부서 / 응답자</th>' : '') +
                    '<th>응답 내용</th>' +
                    '</tr></thead><tbody>';
                for (var k = 0; k < sec.entries.length; k++) {
                    var e = sec.entries[k];
                    html += '<tr>' +
                        '<td class="c">' + (k + 1) + '</td>' +
                        (!isAnon ? ('<td class="l pr-who">' + esc(e.who) + '</td>') : '') +
                        '<td class="l pr-pre">' + esc(e.text) + '</td>' +
                        '</tr>';
                }
                html += '</tbody></table></div>';
            }
            html += '</div>';
            return html;
        }

        var textSectionHtml = renderTextResponsesSection(analyticsData.responseList);

        var bodyHtml =
            '<table class="p-page-wrap">' +
            '<thead><tr><td class="p-page-space"><div class="p-space-top">&nbsp;</div></td></tr></thead>' +
            '<tfoot><tr><td class="p-page-space"><div class="p-space-bot">&nbsp;</div></td></tr></tfoot>' +
            '<tbody><tr><td class="p-page-body">' +
            '<div class="pr-doc">' +
                '<div class="pr-header">' +
                    '<div class="pr-title">' + esc(title) + '</div>' +
                    '<div class="pr-meta">' +
                        '<span><strong>설문 ID:</strong> ' + esc(info.surveyId || '') + '</span>' +
                        '<span><strong>대상 시스템:</strong> ' + esc(sysNm) + '</span>' +
                        '<span><strong>설문 기간:</strong> ' + esc(periodTxt) + '</span>' +
                        '<span><strong>출력일시:</strong> ' + esc(printedAt) + '</span>' +
                    '</div>' +
                    (filterSummary ? ('<div class="pr-filter"><strong>조회 조건:</strong> ' + esc(filterSummary) + '</div>') : '') +
                '</div>' +
                '<div class="pr-kpi-grid">' +
                    '<div class="pr-kpi"><div class="pr-kpi-l">조회 응답 수</div><div class="pr-kpi-v">' + (sum.totalCount || 0) + '건</div><div class="pr-kpi-s">' + esc(targetSub) + '</div></div>' +
                    '<div class="pr-kpi"><div class="pr-kpi-l">실질 활성 사용자 (주1회↑)</div><div class="pr-kpi-v">' + Number(sum.activeUserRate || 0).toFixed(1) + '%</div><div class="pr-kpi-s">주1회↑ ' + (sum.activeUserCnt || 0) + '명 / 실질 ' + Number(sum.effectiveActiveRate || 0).toFixed(1) + '%</div></div>' +
                    '<div class="pr-kpi"><div class="pr-kpi-l">업무 시간 단축 체감 (Q9)</div><div class="pr-kpi-v">' + Number(sum.q9ReducedRate || 0).toFixed(1) + '%</div><div class="pr-kpi-s">단축 ' + (sum.q9ReducedCnt || 0) + '명 / 유효 ' + (sum.q9ValidCnt || 0) + '명</div></div>' +
                    '<div class="pr-kpi"><div class="pr-kpi-l">전반적 만족도 (Q13)</div><div class="pr-kpi-v">' + Number(sum.q13Avg || 0).toFixed(2) + '점</div><div class="pr-kpi-s">Top-2(4~5점): ' + Number(sum.q13Top2Rate || 0).toFixed(1) + '% / SD ' + Number(sum.q13StdDev || 0).toFixed(2) + '</div></div>' +
                '</div>' +
                '<div class="pr-grid">' + cardsHtml + '</div>' +
                textSectionHtml +
                '<div class="pr-footer">' + esc(info.deptTeamNm || '전산실') + ' · ' + esc(info.surveyId || '') + ' · 출력일시 ' + esc(printedAt) + '</div>' +
            '</div>' +
            '</td></tr></tbody></table>';

        var css =
            '@page { size: A4 portrait; margin: 0; }' +
            '* { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }' +
            'html, body { margin: 0; padding: 0; width: 100%; font-family: "Malgun Gothic", "Noto Sans KR", Dotum, sans-serif; font-size: 8.6pt; line-height: 1.38; color: #111; background: #fff; }' +
            '.p-page-wrap { width: 100%; border-collapse: collapse; border: none; }' +
            '.p-page-wrap > thead { display: table-header-group; }' +
            '.p-page-wrap > tfoot { display: table-footer-group; }' +
            '.p-page-wrap td.p-page-space { padding: 0; border: none; }' +
            '.p-space-top { height: 15mm; line-height: 15mm; font-size: 1pt; color: transparent; }' +
            '.p-space-bot { height: 5mm; line-height: 5mm; font-size: 1pt; color: transparent; }' +
            '.p-page-wrap > tbody > tr > td.p-page-body { padding: 0 9mm; border: none; vertical-align: top; }' +
            '.pr-header { border: 1.5px solid #223b74; border-top: 4px solid #223b74; padding: 8px 11px; margin-bottom: 8px; }' +
            '.pr-title { font-size: 13pt; font-weight: 800; color: #1a2f5e; text-align: center; margin-bottom: 5px; }' +
            '.pr-meta { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 4px 10px; font-size: 8pt; color: #334; border-top: 1px dotted #c5d1e3; padding-top: 4px; }' +
            '.pr-filter { margin-top: 4px; font-size: 8pt; color: #1f3366; background: #f4f7fc; padding: 3px 6px; border-radius: 2px; }' +
            '.pr-kpi-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 6px; margin-bottom: 8px; break-inside: avoid; page-break-inside: avoid; }' +
            '.pr-kpi { border: 1px solid #c5d1e3; border-top: 3px solid #223b74; background: #fafcff; padding: 6px 8px; }' +
            '.pr-kpi-l { font-size: 7.6pt; color: #4a5568; font-weight: 700; }' +
            '.pr-kpi-v { font-size: 13pt; font-weight: 800; color: #1a2f5e; margin: 2px 0; }' +
            '.pr-kpi-s { font-size: 7.2pt; color: #555; }' +
            '.pr-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 7px; }' +
            '.pr-full { grid-column: 1 / -1; }' +
            '.pr-card { border: 1px solid #c5d1e3; background: #fff; padding: 6px 7px; break-inside: avoid; page-break-inside: avoid; }' +
            '.pr-card-head { display: flex; justify-content: space-between; align-items: baseline; gap: 6px; font-size: 8.5pt; font-weight: 700; color: #1a2f5e; border-bottom: 1.5px solid #dce5f2; padding-bottom: 3px; margin-bottom: 4px; }' +
            '.pr-sub { font-size: 7.3pt; font-weight: 400; color: #555; }' +
            '.pr-tbl { width: 100%; border-collapse: collapse; font-size: 7.8pt; }' +
            '.pr-tbl th, .pr-tbl td { border: 1px solid #c6d0df; padding: 3px 4px; vertical-align: middle; }' +
            '.pr-tbl thead th { background: #eef3fa; color: #1f3366; font-weight: 700; text-align: center; font-size: 7.5pt; }' +
            '.pr-tbl td.l { text-align: left; } .pr-tbl td.c { text-align: center; } .pr-tbl td.r { text-align: right; font-variant-numeric: tabular-nums; } .pr-tbl td.b { font-weight: 700; color: #1a2f5e; }' +
            '.pr-bar-w { width: 100%; height: 8px; background: #edf1f7; border-radius: 2px; overflow: hidden; }' +
            '.pr-bar-f { height: 100%; background: #304a8a; }' +
            '.pr-bar-pos { background: #1a7f37; }' +
            '.pr-text-wrap { break-before: page; page-break-before: always; margin-top: 8px; }' +
            '.pr-sec-banner { font-size: 10.5pt; font-weight: 800; color: #1a2f5e; border-left: 4px solid #223b74; background: #eef3fa; padding: 5px 9px; margin-bottom: 8px; }' +
            '.pr-sec-cnt { font-size: 8.5pt; font-weight: 600; color: #4a5568; }' +
            '.pr-text-card { border: 1px solid #c5d1e3; background: #fff; padding: 6px 7px; margin-bottom: 8px; }' +
            '.pr-text-tbl thead { display: table-header-group; }' +
            '.pr-text-tbl tbody tr { break-inside: avoid; page-break-inside: avoid; }' +
            '.pr-who { font-size: 7.5pt; color: #243b6b; font-weight: 600; word-break: keep-all; }' +
            '.pr-pre { white-space: pre-wrap; word-break: break-word; line-height: 1.45; }' +
            '.pr-text-empty { margin-top: 8px; padding: 6px 8px; font-size: 8pt; color: #666; background: #f8fafc; border: 1px dashed #c5d1e3; }' +
            '.pr-footer { margin-top: 8px; text-align: center; font-size: 7.8pt; color: #666; border-top: 1px solid #cfd8e5; padding-top: 5px; }';

        var fullHtml = '<!DOCTYPE html><html lang="ko"><head><meta charset="utf-8"><title>' + esc(title) + '</title>' +
            '<style>' + css + '</style></head><body>' + bodyHtml + '</body></html>';
        openPrintFrame(fullHtml);
    };

    /**
     * 개인별 설문 응답 내용 반영 A4 세로 출력 (단건 / 다건 일괄 공용)
     */
    SV01Common.printIndividualResponses = function (surveyInfo, responses, funcOptions) {
        if (!surveyInfo) {
            alert('출력할 설문 정보가 없습니다.');
            return;
        }
        var list = $.isArray(responses) ? responses : (responses ? [responses] : []);
        if (list.length === 0) {
            alert('출력할 설문 응답이 없습니다.');
            return;
        }

        var esc = SV01Common.escHtml;
        var isAnon = surveyInfo.anonYn === 'Y';
        var includeAi = surveyInfo.aiSecYn === 'Y';
        var sysNm = surveyInfo.systemNm || 'GBS ERP';
        var title = (surveyInfo.surveyTitle || (sysNm + ' 설문조사')) + ' — 개인별 응답 결과';
        var legacyNm = surveyInfo.legacyWorkMethod || '기존 업무 처리 방식';
        var targetWork = surveyInfo.targetWorkNm || '담당 업무';
        var funcs = (funcOptions && funcOptions.length) ? funcOptions : SV01Common.splitLines(surveyInfo.funcOptText);
        var tenureOpts = SV01Common.getTenureOptions(isAnon);
        var printedAt = formatNowYmdHm();

        var q8List = [];
        for (var r = 0; r < SV01Common.REASON_OPTIONS.length; r++) {
            var ro = SV01Common.REASON_OPTIONS[r];
            q8List.push({ code: ro.code, label: ro.label.replace('{LEGACY}', legacyNm) });
        }

        function splitPipe(v) {
            var out = [];
            if (!v) return out;
            var arr = String(v).split('|');
            for (var i = 0; i < arr.length; i++) {
                var t = $.trim(arr[i]);
                if (t) out.push(t);
            }
            return out;
        }

        function renderCheckedOpts(optList, selectedVal, isMulti, cols, etcVal) {
            var selArr = isMulti ? splitPipe(selectedVal) : (selectedVal ? [String(selectedVal)] : []);
            var cls = cols === 3 ? 'p-opts-3' : (cols === 2 ? 'p-opts-2' : (cols === 5 ? 'p-opts-5' : 'p-opts-1'));
            var h = '<div class="' + cls + '">';
            for (var i = 0; i < optList.length; i++) {
                var item = optList[i];
                var code = typeof item === 'string' ? item : item.code;
                var lbl = typeof item === 'string' ? item : item.label;
                var checked = $.inArray(String(code), selArr) >= 0;
                var sym = isMulti ? (checked ? '■' : '□') : (checked ? '●' : '○');
                var clsOpt = checked ? 'p-opt p-opt-sel' : 'p-opt p-opt-dim';
                if (code === 'ETC') {
                    var etcTxt = checked && $.trim(etcVal || '') ? (' : ' + esc(etcVal)) : '';
                    h += '<div class="' + clsOpt + '">' + sym + ' 기타' + etcTxt + '</div>';
                } else {
                    h += '<div class="' + clsOpt + '">' + sym + ' ' + esc(lbl) + '</div>';
                }
            }
            h += '</div>';
            return h;
        }

        function renderCheckedMatrix(items, scales, resp) {
            var h = '<table class="p-tbl"><thead><tr><th style="width:44px;">번호</th><th>평가 항목</th>';
            for (var s = 0; s < scales.length; s++) {
                h += '<th style="width:58px;">' + esc(scales[s].shortLabel) + '</th>';
            }
            h += '</tr></thead><tbody>';
            for (var i = 0; i < items.length; i++) {
                var it = items[i];
                var val = String(resp[it.key] || '');
                h += '<tr><td class="c b">' + esc(it.no) + '</td><td class="l">' + esc(it.label) + '</td>';
                for (var j = 0; j < scales.length; j++) {
                    var hit = val === String(scales[j].code);
                    h += '<td class="c' + (hit ? ' p-cell-sel' : ' p-cell-dim') + '">' + (hit ? '●' : '○') + '</td>';
                }
                h += '</tr>';
            }
            h += '</tbody></table>';
            return h;
        }

        function renderTextBox(val) {
            var t = $.trim(val || '');
            if (!t) {
                return '<div class="p-ans-box p-ans-empty">(미작성)</div>';
            }
            return '<div class="p-ans-box">' + esc(t).replace(/\r\n|\r|\n/g, '<br>') + '</div>';
        }

        var funcOptsWithEtc = [];
        for (var fi = 0; fi < funcs.length; fi++) {
            funcOptsWithEtc.push({ code: funcs[fi], label: funcs[fi] });
        }
        funcOptsWithEtc.push({ code: 'ETC', label: '기타 (직접 입력)' });

        var pagesHtml = '';
        for (var idx = 0; idx < list.length; idx++) {
            var resp = list[idx] || {};
            var isNever = resp.q4Freq === 'NEVER';
            var showQ8 = resp.q4Freq === 'M1_3' || resp.q4Freq === 'RARE' || isNever;

            var whoHtml = isAnon
                ? ('<span><strong>제출일:</strong> ' + esc(resp.submitDt || '-') + '</span>' +
                   '<span><strong>참여 채널:</strong> ' + esc(resp.channelCd || '-') + '</span>' +
                   '<span><strong>소속 부서:</strong> ' + esc(resp.q1Dept === 'ETC' ? ('기타(' + (resp.q1DeptEtc || '') + ')') : SV01Common.labelOf('', resp.q1Dept)) + '</span>')
                : ('<span><strong>소속 부서:</strong> ' + esc(resp.respDeptNm || resp.q1Dept || '-') + '</span>' +
                   '<span><strong>성명 / 직급:</strong> ' + esc((resp.respUserNm || '-') + (resp.respLevelNm ? (' ' + resp.respLevelNm) : '')) + '</span>' +
                   '<span><strong>로그인ID:</strong> ' + esc(resp.respUserId || '-') + '</span>' +
                   '<span><strong>제출일시:</strong> ' + esc(resp.submitDttm || resp.submitDt || '-') + ' (' + esc(resp.channelCd || '-') + ')</span>');

            var usageSecHtml = '';
            if (isNever) {
                usageSecHtml = '<div class="p-skip-banner">※ Q4에서 <strong>\'전혀 사용하지 않음\'</strong>을 선택하여 Q5~Q7 및 Q9~Q15는 건너뛰었습니다.</div>';
            } else {
                var q12ImproveHtml = $.trim(resp.q12ImproveTxt || '')
                    ? ('<div style="margin-top:4px;"><div style="font-size:8.2pt; font-weight:700; color:#7c5200;">▶ Q12 부정 응답(1~2점) 개선 요청 의견</div>' + renderTextBox(resp.q12ImproveTxt) + '</div>')
                    : '';

                usageSecHtml =
                    '<div class="p-q"><div class="p-qt">Q5. ' + esc(sysNm) + ' 실제 업무 사용 기간</div>' +
                        renderCheckedOpts(SV01Common.PERIOD_OPTIONS, resp.q5Period, false, 3) + '</div>' +
                    '<div class="p-q"><div class="p-qt">Q6. ' + esc(sysNm) + ' 주로 활용하는 업무/기능 (복수 선택)</div>' +
                        renderCheckedOpts(funcOptsWithEtc, resp.q6Funcs, true, 2, resp.q6FuncsEtc) + '</div>' +
                    '<div class="p-q"><div class="p-qt">Q7. ' + esc(sysNm) + ' 주 사용 환경</div>' +
                        renderCheckedOpts(SV01Common.ENV_OPTIONS, resp.q7Env, false, 2, resp.q7EnvEtc) + '</div>' +

                    '<div class="p-sec">3. 업무 변화 및 효과 <span class="p-sec-sub">(시스템 사용 전 대비)</span></div>' +
                    '<div class="p-q"><div class="p-qt">Q9. ' + esc(targetWork) + ' 처리 소요 시간 변화</div>' +
                        renderCheckedOpts(SV01Common.TIME_CHG_OPTIONS, resp.q9TimeChg, false, 2) + '</div>' +
                    '<div class="p-q"><div class="p-qt">Q9-1. 시스템 사용 전후 대표 변화 업무 및 주간 소요 시간 변화</div>' +
                        '<div class="p-inline-ans"><strong>대표 변화 업무명:</strong> ' + ($.trim(resp.q9MainTask || '') ? esc(resp.q9MainTask) : '<span style="color:#888;">(미입력)</span>') + '</div>' +
                        renderCheckedOpts(SV01Common.WEEKLY_CHG_OPTIONS, resp.q9WeeklyChg, false, 2) + '</div>' +
                    '<div class="p-q"><div class="p-qt">Q10. 시스템 사용 전 대비 항목별 변화 정도</div>' +
                        renderCheckedMatrix(SV01Common.Q10_ITEMS, SV01Common.Q10_SCALES, resp) + '</div>' +
                    '<div class="p-q"><div class="p-qt">Q11. ' + esc(sysNm) + ' 사용 전후 구체적 변화 사례</div>' +
                        '<div style="font-size:8.2pt; font-weight:700; color:#445; margin-top:2px;">① 시스템 사용 전 (Before)</div>' + renderTextBox(resp.q11BeforeTxt) +
                        '<div style="font-size:8.2pt; font-weight:700; color:#1f3366; margin-top:4px;">② 시스템 사용 후 (After)</div>' + renderTextBox(resp.q11ChangeTxt) + '</div>' +

                    '<div class="p-sec">4. 사용성 및 만족도</div>' +
                    '<div class="p-q"><div class="p-qt">Q12. 현재 ' + esc(sysNm) + ' 사용 환경 동의 정도</div>' +
                        renderCheckedMatrix(SV01Common.Q12_ITEMS, SV01Common.Q12_SCALES, resp) + q12ImproveHtml + '</div>' +
                    '<div class="p-q"><div class="p-qt">Q13. ' + esc(sysNm) + ' 전반적 만족도</div>' +
                        renderCheckedOpts(SV01Common.Q13_OPTIONS, resp.q13Satisfaction, false, 5) + '</div>' +

                    '<div class="p-sec">5. 불편 사항과 개선 요구</div>' +
                    '<div class="p-q"><div class="p-qt">Q14. ' + esc(sysNm) + ' 사용 중 가장 큰 불편 사항 (최대 2개)</div>' +
                        renderCheckedOpts(SV01Common.PAIN_OPTIONS, resp.q14Pains, true, 2, resp.q14PainsEtc) + '</div>' +
                    '<div class="p-q"><div class="p-qt">Q15. 향후 최우선 개선 항목</div>' +
                        renderCheckedOpts(SV01Common.PRIORITY_OPTIONS, resp.q15Priority, false, 2, resp.q15PriorityEtc) + '</div>';
            }

            var q8Html = showQ8
                ? ('<div class="p-q" style="background:#fffdf5; padding:5px 6px;"><div class="p-qt">Q8. 사용하지 않거나 적게 사용하는 이유 (복수 선택)</div>' +
                   renderCheckedOpts(q8List, resp.q8Reasons, true, 1, resp.q8ReasonsEtc) + '</div>')
                : '';

            var sec5CommonHead = isNever ? '<div class="p-sec">5. 불편 사항과 개선 요구</div>' : '';
            var q16FollowupHtml = isAnon ? '' :
                '<div class="p-q"><div class="p-qt">Q16-1. 개선·확인 시급 메뉴/화면 및 전산실 후속 협의 의향</div>' +
                    '<div class="p-inline-ans"><strong>개선·확인 시급 ERP 메뉴/화면명:</strong> ' + ($.trim(resp.q16TargetMenu || '') ? esc(resp.q16TargetMenu) : '<span style="color:#888;">(미입력)</span>') + '</div>' +
                    renderCheckedOpts(SV01Common.FOLLOWUP_OPTIONS, resp.q16FollowupYn, false, 1) + '</div>';

            var aiSecHtml = !includeAi ? '' :
                '<div class="p-sec">6. 생성형 AI · RAG 챗봇 서비스 수요 조사</div>' +
                '<div class="p-q"><div class="p-qt">Q17. 생성형 AI RAG 챗봇 희망 기능 (최대 3개)</div>' +
                    renderCheckedOpts(SV01Common.AI_RAG_FUNC_OPTIONS, resp.qAiRagFuncs, true, 1, resp.qAiRagFuncsEtc) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q18. RAG 우선 임베딩 희망 사내 자료 (복수 선택)</div>' +
                    renderCheckedOpts(SV01Common.AI_EMBED_DOC_OPTIONS, resp.qAiEmbedDocs, true, 2, resp.qAiEmbedDocsEtc) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q19. 추가 구현 희망 생성형 AI 서비스</div>' + renderTextBox(resp.qAiNewSvcTxt) + '</div>' +
                '<div class="p-q"><div class="p-qt">Q20. 생성형 AI 운영 우려·요청 사항</div>' + renderTextBox(resp.qAiConcernTxt) + '</div>';

            var freeSecNo = includeAi ? '7' : '6';
            var freeQNo = includeAi ? 'Q21' : 'Q17';
            var breakCls = (idx < list.length - 1) ? ' p-page-break' : '';

            pagesHtml +=
                '<div class="p-doc' + breakCls + '">' +
                    '<div class="p-header">' +
                        '<div class="p-title">' + esc(surveyInfo.surveyTitle || (sysNm + ' 설문조사')) + ' (개인별 응답 결과)</div>' +
                        '<div class="p-who-bar">' + whoHtml + '</div>' +
                    '</div>' +

                    '<div class="p-sec">1. 응답자 기본 정보</div>' +
                    '<div class="p-q"><div class="p-qt">Q3. 근속 기간</div>' +
                        renderCheckedOpts(tenureOpts, resp.q3Tenure, false, 3) + '</div>' +

                    '<div class="p-sec">2. 시스템 사용 현황</div>' +
                    '<div class="p-q"><div class="p-qt">Q4. 최근 1개월 ' + esc(sysNm) + ' 사용 빈도</div>' +
                        renderCheckedOpts(SV01Common.FREQ_OPTIONS, resp.q4Freq, false, 2) + '</div>' +
                    q8Html +
                    usageSecHtml +
                    sec5CommonHead +
                    '<div class="p-q"><div class="p-qt">Q16. 추가로 반영되면 좋을 업무 또는 기능</div>' + renderTextBox(resp.q16AddFuncTxt) + '</div>' +
                    q16FollowupHtml +
                    aiSecHtml +

                    '<div class="p-sec">' + freeSecNo + '. 자유 의견</div>' +
                    '<div class="p-q"><div class="p-qt">' + freeQNo + '. 자유 의견</div>' + renderTextBox(resp.q17FreeTxt) + '</div>' +

                    '<div class="p-footer">' + esc(surveyInfo.surveyId || '') + ' · ' + esc(sysNm) + ' · 출력일시 ' + esc(printedAt) + (list.length > 1 ? (' (' + (idx + 1) + ' / ' + list.length + ')') : '') + '</div>' +
                '</div>';
        }

        var bodyHtml =
            '<table class="p-page-wrap">' +
            '<thead><tr><td class="p-page-space"><div class="p-space-top">&nbsp;</div></td></tr></thead>' +
            '<tfoot><tr><td class="p-page-space"><div class="p-space-bot">&nbsp;</div></td></tr></tfoot>' +
            '<tbody><tr><td class="p-page-body">' + pagesHtml + '</td></tr></tbody></table>';

        var css =
            '@page { size: A4 portrait; margin: 0; }' +
            '* { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }' +
            'html, body { margin: 0; padding: 0; width: 100%; font-family: "Malgun Gothic", "Noto Sans KR", Dotum, sans-serif; font-size: 8.8pt; line-height: 1.4; color: #111; background: #fff; }' +
            '.p-page-wrap { width: 100%; border-collapse: collapse; border: none; }' +
            '.p-page-wrap > thead { display: table-header-group; }' +
            '.p-page-wrap > tfoot { display: table-footer-group; }' +
            '.p-page-wrap td.p-page-space { padding: 0; border: none; }' +
            '.p-space-top { height: 15mm; line-height: 15mm; font-size: 1pt; color: transparent; }' +
            '.p-space-bot { height: 5mm; line-height: 5mm; font-size: 1pt; color: transparent; }' +
            '.p-page-wrap > tbody > tr > td.p-page-body { padding: 0 9mm; border: none; vertical-align: top; }' +
            '.p-doc { width: 100%; }' +
            '.p-page-break { break-after: page; page-break-after: always; }' +
            '.p-header { border: 1.5px solid #223b74; border-top: 4px solid #223b74; padding: 8px 11px; margin-bottom: 8px; }' +
            '.p-title { font-size: 12.5pt; font-weight: 800; color: #1a2f5e; text-align: center; margin-bottom: 5px; }' +
            '.p-who-bar { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 4px 12px; font-size: 8.3pt; color: #1f3366; background: #f3f7fc; border: 1px solid #cfdbe9; padding: 5px 8px; }' +
            '.p-sec { background: #eef3fa; border-left: 4px solid #223b74; border-top: 1px solid #cfdbe9; border-bottom: 1px solid #cfdbe9; padding: 3.5px 8px; font-size: 9.4pt; font-weight: 700; color: #1a2f5e; margin: 8px 0 5px 0; break-after: avoid; page-break-after: avoid; }' +
            '.p-sec-sub { font-size: 8pt; font-weight: 400; color: #555; margin-left: 4px; }' +
            '.p-q { margin-bottom: 6px; padding-bottom: 5px; border-bottom: 1px dotted #d7dde6; break-inside: avoid; page-break-inside: avoid; }' +
            '.p-qt { font-size: 8.8pt; font-weight: 700; color: #111; margin-bottom: 3px; }' +
            '.p-opts-1 { display: block; }' +
            '.p-opts-2 { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 2px 10px; }' +
            '.p-opts-3 { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 2px 8px; }' +
            '.p-opts-5 { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 4px; }' +
            '.p-opt { font-size: 8.3pt; padding: 1px 2px; }' +
            '.p-opt-sel { color: #162b54; font-weight: 800; background: #eef4ff; border-radius: 2px; }' +
            '.p-opt-dim { color: #8c95a3; }' +
            '.p-inline-ans { font-size: 8.3pt; color: #162b54; background: #f8fafd; border: 1px solid #d5e1f2; padding: 3px 7px; margin-bottom: 4px; }' +
            '.p-ans-box { width: 100%; min-height: 28px; border: 1px solid #b5c0d0; border-radius: 2px; padding: 5px 7px; margin-top: 2px; background: #fbfdff; font-size: 8.4pt; color: #111; line-height: 1.45; word-break: break-word; }' +
            '.p-ans-empty { color: #999; background: #fafafa; font-style: italic; }' +
            '.p-skip-banner { margin: 6px 0; padding: 6px 9px; background: #fff9e8; border: 1px solid #ecd490; color: #6b4c00; font-size: 8.4pt; }' +
            '.p-tbl { width: 100%; border-collapse: collapse; font-size: 8pt; margin-top: 2px; }' +
            '.p-tbl th, .p-tbl td { border: 1px solid #aeb9c9; padding: 3.5px 4px; vertical-align: middle; }' +
            '.p-tbl thead th { background: #f0f4fa; color: #1f3366; font-weight: 700; text-align: center; font-size: 7.6pt; }' +
            '.p-tbl td.c { text-align: center; } .p-tbl td.l { text-align: left; } .p-tbl td.b { font-weight: 700; }' +
            '.p-cell-sel { background: #e8f0fe; color: #162b54; font-weight: 800; font-size: 11pt; }' +
            '.p-cell-dim { color: #c4cbd6; font-size: 10pt; }' +
            '.p-footer { margin-top: 8px; text-align: center; font-size: 7.8pt; color: #555; border-top: 1px solid #cfd8e5; padding-top: 5px; }';

        var fullHtml = '<!DOCTYPE html><html lang="ko"><head><meta charset="utf-8"><title>' + esc(title) + '</title>' +
            '<style>' + css + '</style></head><body>' + bodyHtml + '</body></html>';
        openPrintFrame(fullHtml);
    };

    window.SV01Common = SV01Common;
})(window, jQuery);
