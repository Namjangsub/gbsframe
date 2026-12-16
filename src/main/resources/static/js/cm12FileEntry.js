/*
 * CM12 통합파일관리 (CM1201M01 / CM1202M01) 공용 등록화면 매핑 · 권한검증 · 화면이동 유틸
 * - 기본 데이터 소스는 DB 공통코드 TB_CM05M01 (CODE_KIND = 'DRPDIV') 이며,
 *   CODE_RPRC(fileTrgtTyp), CODE_NM(화면명), CODE_ETC(화면 URL, '/static/...' 형식), DZ_CODE(부모메뉴ID)를 우선 사용한다.
 * - DB에 URL/부모메뉴ID가 비어 있는 기존 코드에 한해 아래 entryPgmConfig 기본값을 fallback으로 사용한다.
 */
const entryPgmConfig = {
	"TB_BM99P01": { url: "/static/html/admin/bm/bm99/BM9901P01.html", width: 1000, height: 700, parentMenuId: "NONE", label: "매뉴얼" },					// 매뉴얼
	"TB_CM09M01": { url: "/static/html/admin/cm/cm09/CM0902P02.html", width: 1400, height: 870, actionType: "U", parentMenuId: "CM0901M02", label: "공지사항" },	// 공지사항
	"TB_CM14M01": { url: "/static/html/admin/cm/cm14/CM1401P01.html", width: 1400, height: 870, actionType: "U", parentMenuId: "CM1401M01", label: "자료실" },	// 자료실
	"TB_BM02M01": { url: "/static/html/admin/bm/bm02/BM0202P01.html", width: 1500, height: 870, actionType: "U", parentMenuId: "BM0201M01", label: "거래처관리" },	// 거래처관리
	"BM0501P01": { url: "/static/html/user/bm/bm05/BM0501P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "BM0501M01", label: "자재마스터" },	// 자재마스터
	"BM1001P01": { url: "/static/html/user/bm/bm10/BM1001P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "BM1001M01", label: "제품마스터" },	// 제품마스터
	"CM1601M01": { url: "/static/html/admin/cm/cm16/CM1601P01.html", width: 1100, height: 850, actionType: "U", parentMenuId: "CM1601M01", label: "업무요청" },	// 업무요청
	"BM1601P01": { url: "/static/html/admin/bm/bm16/BM1601P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "BM1601M01", label: "프로젝트관리" },	// 프로젝트관리
	"BM1601P02": { url: "/static/html/admin/bm/bm16/BM1601P02.html", width: 1200, height: 880, actionType: "U", parentMenuId: "BM1601M01", label: "프로젝트이슈관리" },	// 프로젝트이슈관리
	// 임팀장주간회의자료(PM1002M11)는 새탭으로 열기
	"CR0101M01": { url: "/static/html/user/cr/cr01/CR0101P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "CR0101M01", label: "영업견적서" },	// 영업견적서
	"CR0202P01": { url: "/static/html/user/cr/cr02/CR0202P01.html", width: 1800, height: 870, actionType: "U", parentMenuId: "CR0201M02", label: "영업수주" },	// 영업수주
	"CR0201M01": { url: "/static/html/user/cr/cr02/CR0202P01.html", width: 1800, height: 870, actionType: "U", parentMenuId: "CR0201M02", label: "영업수주", hideInFilter: true },	// 영업수주(구)
	"CR5001P01": { url: "/static/html/user/cr/cr50/CR5001P01.html", width: 1800, height: 850, actionType: "U", parentMenuId: "CR5001M01", label: "PFU" },	// PFU
	"CR5101P01": { url: "/static/html/user/cr/cr51/CR5101P01.html", width: 1800, height: "bh_50", actionType: "U", parentMenuId: "CR5101M01", label: "PFU설비기본정보" },	// PFU설비기본정보
	"CR0701P01": { url: "/static/html/user/cr/cr07/CR0701P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "CR0701M01", label: "매출확정" },	// 매출확정
	"CR0801P01": { url: "/static/html/user/cr/cr08/CR0801P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "CR0801M01", label: "매출계산서" },	// 매출계산서
	"CR0501P01": { url: "/static/html/user/cr/cr05/CR0501P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "CR0501M01", label: "영업수금" },	// 영업수금
	"CR1601P01": { url: "/static/html/user/cr/cr16/CR1601P01.html", width: 1300, height: 810, actionType: "U", parentMenuId: "CR1601M01", label: "년간사업계획" },	// 년간사업계획
	"BM1101P01": { url: "/static/html/user/bm/bm11/BM1101P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "BM1101M01", label: "구매단가" },	// 구매단가
	"SM0101P01": { url: "/static/html/user/sm/sm01/SM0101P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "SM0101M01", label: "구매BOM" },	// 구매BOM
	"SM0201P01": { url: "/static/html/user/sm/sm02/SM0201P01.html", width: 1800, height: 850, actionType: "U", parentMenuId: "SM0201M01", label: "매입발주" },	// 매입발주
	"SM0201M01": { url: "/static/html/user/sm/sm02/SM0201P01.html", width: 1800, height: 850, actionType: "U", parentMenuId: "SM0201M01", label: "매입발주", hideInFilter: true },	// 매입발주(구)
	"SM071P01": { url: "/static/html/user/sm/sm07/SM0701P01.html", width: 1600, height: 870, actionType: "U", parentMenuId: "SM0701M01", label: "공급업체확인" },	// 공급업체확인
	"SM0301P01": { url: "/static/html/user/sm/sm03/SM0301P01.html", width: 1600, height: 870, actionType: "U", parentMenuId: "SM0301M01", label: "매입입고" },	// 매입입고
	"SM0301M01": { url: "/static/html/user/sm/sm03/SM0301P01.html", width: 1600, height: 870, actionType: "U", parentMenuId: "SM0301M01", label: "매입입고", hideInFilter: true },	// 매입입고(구)
	"SM0501P01": { url: "/static/html/user/sm/sm05/SM0501P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "SM0501M01", label: "폐기등록" },	// 폐기등록
	"SM0601P01": { url: "/static/html/user/sm/sm06/SM0601P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "SM0601M01", label: "반품등록" },	// 반품등록
	"SM0901P01": { url: "/static/html/user/sm/sm09/SM0901P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "SM0901M01", label: "재고조정" },	// 재고조정
	"SM1001P01": { url: "/static/html/user/sm/sm10/SM1001P01.html", width: 1500, height: 850, actionType: "U", parentMenuId: "SM1001M01", label: "구매비용" },	// 구매비용
	"SM2001P01": { url: "/static/html/user/sm/sm20/SM2001P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "SM2001M01", label: "계산서발행" },	// 계산서발행
	"SM0401P01": { url: "/static/html/user/sm/sm04/SM0401P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "SM0401M01", label: "자재출고관리" },	// 자재출고관리
	"PM0201P01": { url: "/static/html/user/pm/pm02/PM0201P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "PM0201M01", label: "자재반출관리" },	// 자재반출관리
	"PM0301P01": { url: "/static/html/user/pm/pm03/PM0301P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "PM0301M01", label: "제품출고관리" },	// 제품출고관리
	"SM1101P01": { url: "/static/html/user/sm/sm11/SM1101P01.html", width: 1500, height: "bh_50", actionType: "U", parentMenuId: "SM1101M01", label: "외주관리" },	// 외주관리
	"PM5001P01_M": { url: "/static/html/user/pm/pm50/PM5001P01.html", width: 1100, height: 750, actionType: "U", parentMenuId: "PM5001M01", label: "출장자사진" },	// 출장자 사진
	"PM5001M01": { url: "/static/html/user/pm/pm50/PM5001P01.html", width: 1100, height: 750, actionType: "U", parentMenuId: "PM5001M01", label: "출장자사진PC" },	// 출장자 사진PC
	"CR1001P01": { url: "/static/html/user/cr/cr10/CR1001P01.html", width: 1400, height: 800, actionType: "U", parentMenuId: "CR1001M01", label: "물류진행요청" },	// 물류진행요청
	"CR1001P03": { url: "/static/html/user/cr/cr10/CR1001P03.html", width: 1300, height: 780, actionType: "U", parentMenuId: "CR1001M01", label: "물류진행요청(조회)" },	// 물류진행요청 조회/비용
	"CR1003P01": { url: "/static/html/user/cr/cr10/CR1003P01.html", width: 1080, height: "bh_50", actionType: "U", parentMenuId: "CR1002M01", label: "물류비용관리" },	// 포장비·물류비 정산
	"CR1002M01": { url: "/static/html/user/cr/cr10/CR1002M01.html", openTab: true, tabName: "CR1002M01_TAB", parentMenuId: "CR1002M01", label: "물류·포장비현황", hideInFilter: true },	// 수주별 물류·포장비 현황
	"TR0101P01": { url: "/static/html/user/tr/tr01/TR0101P01.html", width: 1300, height: 760, actionType: "U", parentMenuId: "TR0101M01", label: "배차관리" },	// 배차관리
	"WB2101P02": { url: "/static/html/user/wb/wb21/WB2101P01.html", width: 1300, height: 850, actionType: "U", parentMenuId: "WB2101M02", label: "과제관리" },	// 과제관리
	"WB2101P01": { url: "/static/html/user/wb/wb21/WB2101P01.html", width: 1300, height: 850, actionType: "U", parentMenuId: "WB2101M02", label: "과제메뉴얼" },	// 과제 메뉴얼
	"WB2101M02": { url: "/static/html/user/wb/wb21/WB2101P01.html", width: 1300, height: 850, actionType: "U", parentMenuId: "WB2101M02", label: "과제관리", hideInFilter: true },	// 과제관리(구)
	"WB2101M03": { url: "/static/html/user/wb/wb21/WB2101P01.html", width: 1300, height: 850, actionType: "U", parentMenuId: "WB2101M02", label: "과제관리", hideInFilter: true },	// 과제관리(하이브리드)
	"WB2201P02": { url: "/static/html/user/wb/wb22/WB2201P02.html", width: 1200, height: 700, actionType: "U", parentMenuId: "WB2201M02", label: "TASK실적" },	// TASK 실적
	"WB2201P07_BF": { url: "/static/html/user/wb/wb22/WB2201P07.html", width: 1200, height: 800, actionType: "U", parentMenuId: "WB2201M02", label: "출고전후사진(출고전)" },	// 출고전후사진(출고전)
	"WB2201P07_AF": { url: "/static/html/user/wb/wb22/WB2201P07.html", width: 1200, height: 800, actionType: "U", parentMenuId: "WB2201M02", label: "출고전후사진(출고후)" },	// 출고전후사진(출고후)
	"WB2401P01": { url: "/static/html/user/wb/wb24/WB2401P01.html", width: 1200, height: 870, actionType: "I", parentMenuId: "WB2401M01", label: "일정계획문제" },	// 일정계획문제
	"WB2401P11": { url: "/static/html/user/wb/wb24/WB2401P11.html", width: 1200, height: 870, actionType: "I", parentMenuId: "WB2401M01", label: "일정실적문제" },	// 일정실적문제
	"WB2501P01": { url: "/static/html/user/wb/wb25/WB2501P01.html", width: 1500, height: 700, actionType: "U", parentMenuId: "WB2501M01", label: "과제평가" },	// 과제평가
	"IM0101P01": { url: "/static/html/user/im/im01/IM0101P01.html", width: 1600, height: 860, actionType: "U", parentMenuId: "IM0101M01", label: "개선제안서" },	// 개선제안서
	"CR1101P01": { url: "/static/html/user/cr/cr11/CR1101P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "CR1101M01", label: "실행원가관리" },	// 실행원가관리
	"QM0101P01": { url: "/static/html/user/qm/qm01/QM0101P01.html", width: 1600, height: 870, actionType: "U", parentMenuId: "QM0101M01", label: "발주및출장요청" },	// 발주및출장요청
	"QM0101P03": { url: "/static/html/user/qm/qm01/QM0101P03.html", width: 1600, height: 870, actionType: "U", parentMenuId: "QM0101M01", label: "발주및출장결과" },	// 발주및출장결과
	"QM0201P01": { url: "/static/html/user/qm/qm02/QM0201P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "QM0201M01", label: "발주및출장요청서고찰" },	// 발주및출장요청서고찰
	"PM0101M01": { url: "/static/html/user/pm/pm01/PM0101P01.html", width: 1100, height: 750, actionType: "I", parentMenuId: "PM0101M01", label: "작업일보" },	// 작업일보
	"PM0101M01_M": { url: "/static/html/user/pm/pm01/PM0101P01.html", width: 1100, height: 750, actionType: "I", parentMenuId: "PM0101M01", label: "작업일보(모바일)", hideInFilter: true },	// 작업일보
	"PM0101P01": { url: "/static/html/user/pm/pm01/PM0101P01.html", width: 1100, height: 750, actionType: "I", parentMenuId: "PM0101M01", label: "작업일보", hideInFilter: true },	// 작업일보(팝업)
	"PM2001M01": { url: "/static/html/user/pm/pm20/PM2001M01.html", openTab: true, tabName: "PM2001M01_TAB", parentMenuId: "PM2001M01", label: "회의록" },	// 회의록
	"PM4001P01": { url: "/static/html/user/pm/pm40/PM4001P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "PM4001M01", label: "작업일보결과표" },	// 작업일보결과표
	"PM4001M01_M": { url: "/static/html/user/pm/pm40/PM4001P01.html", width: 1600, height: 850, actionType: "U", parentMenuId: "PM4001M01", label: "작업일보결과표", hideInFilter: true },	// 작업일보결과표(모바일)
	"PM0701P01": { url: "/static/html/user/pm/pm07/PM0701P01.html", width: 1100, height: 700, actionType: "U", parentMenuId: "PM0701M01", label: "휴가신청" },	// 휴가신청
	"PM0701P01_M": { url: "/static/html/user/pm/pm07/PM0701P01.html", width: 1100, height: 700, actionType: "U", parentMenuId: "PM0701M01", label: "휴가신청", hideInFilter: true },	// 휴가신청(모바일)
	"PM0801P01": { url: "/static/html/user/pm/pm08/PM0801P01.html", width: 1100, height: 800, actionType: "U", parentMenuId: "PM0801M01", label: "휴일대체근무신청" },	// 휴일대체근무신청
	"PM5101P01": { url: "/static/html/user/pm/pm51/PM5101P01.html", width: 1800, height: 900, actionType: "U", parentMenuId: "PM5101M01", label: "출장신청서" },	// 출장신청서
	"PM5102P01": { url: "/static/html/user/pm/pm51/PM5102P01.html", width: 1800, height: 900, actionType: "U", parentMenuId: "PM5102M01", label: "출장복명서" },	// 출장복명서
	"PM5104P01": { url: "/static/html/user/pm/pm51/PM5104P01.html", width: 1500, height: 860, actionType: "U", parentMenuId: "PM5104M01", label: "항공권발권신청" },	// 항공권발권신청
	"PM5105_PP": { url: "/static/html/user/pm/pm51/PM5105M01.html", openTab: true, tabName: "PM5105M01_TAB", parentMenuId: "PM5105M01", label: "여권/비자관리" },	// 여권/비자관리(여권)
	"PM5105_VISA": { url: "/static/html/user/pm/pm51/PM5105M01.html", openTab: true, tabName: "PM5105M01_TAB", parentMenuId: "PM5105M01", label: "여권/비자관리", hideInFilter: true },	// 여권/비자관리(비자)
	"CM2501P01": { url: "/static/html/admin/cm/cm25/CM2501P01.html", width: 1100, height: 850, actionType: "U", parentMenuId: "CM2501M01", label: "지출결의서" }	// 지출결의서
};

var __cm12DrpdivMap = null;

function loadDrpdivCacheFromSelect(selectSelector) {
	var map = {};
	var $sel = $(selectSelector || '#fileType_S');
	if ($sel.length) {
		$sel.find('option').each(function() {
			var $opt = $(this);
			var rprc = $.trim($opt.attr('data-rprc') || '');
			if (!rprc || rprc === 'undefined' || rprc === 'null') return;
			var etc = $.trim($opt.attr('data-etc') || '');
			var desc = $.trim($opt.attr('data-desc') || '');
			var dzCode = $.trim($opt.attr('data-dz-code') || '');
			map[rprc] = {
				codeId: $.trim($opt.val() || ''),
				codeNm: $.trim($opt.text() || ''),
				codeRprc: rprc,
				codeEtc: (etc === 'undefined' || etc === 'null') ? '' : etc,
				codeDesc: (desc === 'undefined' || desc === 'null') ? '' : desc,
				dzCode: (dzCode === 'undefined' || dzCode === 'null') ? '' : dzCode
			};
		});
	}
	__cm12DrpdivMap = map;
	return map;
}

function getDrpdivInfo(fileTrgtTyp) {
	if (!fileTrgtTyp) return null;
	if (!__cm12DrpdivMap) {
		loadDrpdivCacheFromSelect('#fileType_S');
	}
	return (__cm12DrpdivMap && __cm12DrpdivMap[fileTrgtTyp]) ? __cm12DrpdivMap[fileTrgtTyp] : null;
}

function resolveEntryPgmConfig(fileTrgtTyp) {
	if (!fileTrgtTyp) return null;
	var dbInfo = getDrpdivInfo(fileTrgtTyp);
	var fallback = entryPgmConfig[fileTrgtTyp] || null;
	if (!dbInfo && !fallback) return null;

	var merged = fallback ? Object.assign({}, fallback) : {
		width: 1500,
		height: 850,
		actionType: "U"
	};

	if (dbInfo) {
		if (dbInfo.codeNm) {
			merged.label = dbInfo.codeNm;
		}
		// DB CODE_ETC 에 '/static/...' URL이 등록되어 있으면 DB URL을 우선 적용
		if (dbInfo.codeEtc && dbInfo.codeEtc.indexOf('/static/') === 0) {
			merged.url = dbInfo.codeEtc;
			if (!fallback && /M\d{2}\.html$/i.test(dbInfo.codeEtc)) {
				merged.openTab = true;
			}
		}
		// DB DZ_CODE 에 부모메뉴ID(예: CR1002M01, NONE)가 등록되어 있으면 DB 권한메뉴를 우선 적용
		if (dbInfo.dzCode && /^[A-Za-z0-9_]+$/.test(dbInfo.dzCode)) {
			merged.parentMenuId = dbInfo.dzCode;
		}
	}
	return merged.url ? merged : (fallback || null);
}

function formatFileTrgtTypNm(item) {
	if (!item) return '';
	var dbInfo = getDrpdivInfo(item.fileTrgtTyp);
	var cfg = entryPgmConfig[item.fileTrgtTyp];
	var dispNm = item.fileTrgtTypNm
		|| (dbInfo && dbInfo.codeNm)
		|| (cfg && cfg.label)
		|| (item.fileTrgtTyp === 'PM1002M11' ? '임팀장주간회의' : '')
		|| item.fileTrgtTyp
		|| '';
	if (dispNm) {
		return '<span style="color:#337ab7;cursor:pointer;text-decoration:underline;">' + dispNm + '</span>';
	}
	return '';
}

function checkFileTargetAuth(row, silent) {
	if (!row || !row.fileTrgtTyp) {
		if (!silent) customAlert("등록화면 정보가 없습니다.");
		return false;
	}

	const config = resolveEntryPgmConfig(row.fileTrgtTyp);
	const dbInfo = getDrpdivInfo(row.fileTrgtTyp);
	const targetName = row.fileTrgtTypNm || (dbInfo && dbInfo.codeNm) || (config && config.label) || row.fileTrgtTyp || "해당";

	// 1. 권한 검증용 부모 메뉴 ID 도출 (DB DZ_CODE 우선, 미등록 시 fallback)
	let parentMenuId = "";
	if (row.fileTrgtTyp === 'PM1002M11') {
		parentMenuId = (dbInfo && dbInfo.dzCode) ? dbInfo.dzCode : 'PM1002M11';
	} else if (config && config.parentMenuId) {
		parentMenuId = config.parentMenuId;
	}

	// 2. 부모 메뉴 ID가 있으면 서버에 권한 검증 요청 (NONE인 경우는 공통 도움말 등으로 스킵)
	if (parentMenuId && parentMenuId !== "NONE") {
		let hasAuth = "N";
		postAjaxSync("/admin/cm/cm08/checkMenuAuthority", { userId: jwt.userId, menuId: parentMenuId }, null, function(data) {
			if (data.resultCode === 200 && data.hasAuth === "Y") {
				hasAuth = "Y";
			}
		});

		if (hasAuth !== "Y") {
			if (!silent) customAlert(`[${targetName}] 화면에 대한 접근 권한이 없습니다.`);
			return false;
		}
	} else if (!parentMenuId) {
		if (!silent) customAlert(`[${targetName}] 등록화면의 부모메뉴 권한 정보가 설정되지 않았습니다.`);
		return false;
	}

	return true;
}

function callEntryPgm(row) {
	if (!row || !row.fileTrgtTyp) {
		customAlert("이동할 등록화면 정보가 없습니다.");
		return false;
	}
	if (!row.fileTrgtKey) {
		customAlert("등록화면 키 정보가 없습니다.\n등록화면: " + (row.fileTrgtTypNm || row.fileTrgtTyp));
		return false;
	}

	// 권한 검증
	if (!checkFileTargetAuth(row)) {
		return false;
	}

	// 임팀장 주간회의 자료 (새 탭으로 열기)
	if (row.fileTrgtTyp === 'PM1002M11') {
		let mnDateStr = "";
		let datePart = row.fileTrgtKey.split("-")[0];
		if (datePart.length === 8) {
			mnDateStr = datePart.substring(0, 4) + "-" + datePart.substring(4, 6) + "-" + datePart.substring(6, 8);
		} else if (datePart.length === 10 && datePart.indexOf("-") === 4) {
			mnDateStr = datePart;
		}

		if (!mnDateStr) {
			if (row.fileTrgtKey.match(/^\d{4}-\d{2}-\d{2}/)) {
				mnDateStr = row.fileTrgtKey.substring(0, 10);
			}
		}

		if (!mnDateStr) {
			customAlert("올바른 회의일자 형식이 아닙니다.");
			return false;
		}

		const tabName = "PM1002M11_TAB";
		const url = "/static/html/user/pm/pm10/PM1002M11.html";
		const paramObj = { "mnDate": mnDateStr };
		const query = $.param(paramObj);
		const finalUrl = query ? `${url}?${query}` : url;
		const w = window.open(finalUrl, tabName);
		if (!w) {
			customAlert('팝업 차단을 해제하세요.');
			return false;
		}
		w.focus();
		return true;
	}

	const config = resolveEntryPgmConfig(row.fileTrgtTyp);
	if (!config) {
		customAlert("등록화면 이동이 정의되지 않았습니다.\n등록화면: " + (row.fileTrgtTypNm || row.fileTrgtTyp));
		return false;
	}

	// 새 탭으로 여는 메인형 등록화면 (회의록, 여권/비자관리, 물류·포장비현황 등)
	if (config.openTab) {
		const w = window.open(config.url, config.tabName || (row.fileTrgtTyp + "_TAB"));
		if (!w) {
			customAlert('팝업 차단을 해제하세요.');
			return false;
		}
		w.focus();
		return true;
	}

	// 팝업 파라미터 획득을 위한 백엔드 공통 API 호출 (동기식)
	let targetInfo = {};
	let lookupOk = true;
	postAjaxSync("/admin/cm/cm08/selectMByTargetForPopup", {
		fileTrgtTyp: row.fileTrgtTyp,
		fileTrgtKey: row.fileTrgtKey,
		coCd: row.coCd || jwt.coCd,
		salesCd: row.salesCd || "",
		ordrsNo: row.ordrsNo || ""
	}, null, function(data) {
		if (data.result) {
			targetInfo = data.result;
		} else {
			customAlert("등록화면으로 이동할 수 없습니다.");
			lookupOk = false;
		}
	});
	if (!lookupOk) return false;

	const bh = $('body').height();
	let height = config.height;
	if (height === "bh_50") {
		height = bh - 50;
	}

	// 팝업 공통 파라미터 세팅
	let popupParam = {
		actionType: config.actionType,
		coCd: targetInfo.coCd || row.coCd || jwt.coCd,
		fileTrgtKey: targetInfo.fileTrgtKey || row.fileTrgtKey,
		salesCd: targetInfo.salesCd || row.salesCd || "",
		ordrsNo: targetInfo.ordrsNo || row.ordrsNo || "",
		pgmId: row.fileTrgtTyp
	};

	// 백엔드에서 조회해온 유효 정보만 기본 파라미터로 병합 (null/빈값 덮어쓰기 방지)
	Object.keys(targetInfo).forEach(function(k) {
		if (targetInfo[k] !== null && targetInfo[k] !== undefined && targetInfo[k] !== "") {
			popupParam[k] = targetInfo[k];
		}
	});

	// 각 화면별 특수 파라미터 처리 (가공 데이터나 세션 정보 등 특수 케이스만 분기)
	if (row.fileTrgtTyp == 'QM0101P03') {
		popupParam.deptId = jwt.deptId;
	} else if (row.fileTrgtTyp == 'SM0201P01' || row.fileTrgtTyp == 'SM0201M01') {
		popupParam.userId = jwt.userId;
	} else if (row.fileTrgtTyp == 'TB_BM99P01') {
		popupParam.userId = jwt.userId;
	} else if (row.fileTrgtTyp == 'SM071P01') {
		popupParam.deptId = jwt.userId;
	} else if (row.fileTrgtTyp == 'CM2501P01') {
		popupParam.expendNo = row.fileTrgtKey;
	} else if (row.fileTrgtTyp == 'PM0701P01' || row.fileTrgtTyp == 'PM0701P01_M' || row.fileTrgtTyp == 'PM0801P01') {
		popupParam.reqNo = targetInfo.reqNo || row.fileTrgtKey;
	} else if (row.fileTrgtTyp == 'PM5101P01') {
		popupParam.tripReqNo = targetInfo.tripReqNo || row.fileTrgtKey;
	} else if (row.fileTrgtTyp == 'PM5102P01') {
		popupParam.tripRptNo = targetInfo.tripRptNo || row.fileTrgtKey;
	} else if (row.fileTrgtTyp == 'PM5104P01') {
		popupParam.airReqNo = targetInfo.airReqNo || row.fileTrgtKey;
	} else if (row.fileTrgtTyp == 'PM4001P01' || row.fileTrgtTyp == 'PM4001M01_M') {
		popupParam.workNo = targetInfo.workNo || row.fileTrgtKey;
	} else if (row.fileTrgtTyp == 'BM1601P02') {
		popupParam.issNo = targetInfo.issNo || row.fileTrgtKey;
	} else if (row.fileTrgtTyp == 'CR1003P01') {
		let lgistNo = targetInfo.lgistNo || "";
		if (!lgistNo && row.fileTrgtKey) {
			postAjaxSync("/user/cr/cr10/selectLgistMastInfo", { fileTrgtKey: row.fileTrgtKey }, null, function(res) {
				if (res && res.result && res.result.lgistNo) {
					lgistNo = res.result.lgistNo;
				}
			});
		}
		popupParam.mode = "EDIT_COST";
		popupParam.userId = jwt.userId;
		popupParam.rows = [{
			lgistNo: lgistNo || row.fileTrgtKey,
			fileTrgtKey: row.fileTrgtKey,
			coCd: popupParam.coCd
		}];
	}
	openModal(config.url, config.width, height, "", popupParam, function(data) {});
}
