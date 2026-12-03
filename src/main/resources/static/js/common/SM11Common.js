// ─────────────────────────────────────────────────────────────────────────────────────
// SM11 외주관리 화면 공용 검색 헬퍼 (SM1101M01.html, SM1102M01.html 공용)
// ─────────────────────────────────────────────────────────────────────────────────────

/**
 * 통합검색 입력값이 수주번호 또는 SalesCD 패턴인지 판별한다.
 * (예: 25001, AS25001, 25001-01, 25001-01NVFUP, 2500101NVFUP, AS25001-01NVFUP)
 */
function isOrdrsOrSalesCdSearch(val) {
	var normalized = $.trim(val || '').toUpperCase().replace(/\s+/g, '');
	if (!normalized) return false;
	return /^(?:AS)?\d{5}(?:-[A-Z0-9-]*|\d{2}(?:[A-Z][A-Z0-9-]*)?)?$/.test(normalized);
}

/**
 * 목록 조회 및 엑셀다운로드용 공통 검색 파라미터를 생성한다.
 * 통합검색에 수주번호 또는 SalesCD가 입력되면 dateFieldSelectors에 지정한 일자/년월 조건을 무시한다.
 */
function buildSm11SearchFormData(pageNo, dateFieldSelectors) {
	var formData = {};
	$.each($('[data-search]'), function(idx, elem) {
		formData[$(elem).data("search")] = $(elem).val();
	});
	var searchValue = $.trim($("#searchValue_S").val());
	var ignoreDate = isOrdrsOrSalesCdSearch(searchValue);
	if (dateFieldSelectors) {
		$.each(dateFieldSelectors, function(paramKey, selector) {
			formData[paramKey] = ignoreDate ? '' : ($(selector).val() || '').replace(/\-/g, '');
		});
	}
	formData["pageNo"] = pageNo;
	formData["searchValue"] = searchValue;
	return formData;
}
