/*
 * PM51 출장 공용 표시 요소: 항공권 신청/발권 상태 배지 + 출장신청서 임시저장 라벨
 * 사용 화면: PM6001M01(간트), PM5103M01(출장 캘린더), PM0702M01(근태 캘린더)
 * 배지 스타일은 pm51EnsureTripBadgeStyle()가 head에 1회만 주입한다.
 * 모달이 여러 번 열려 재로드되어도 안전하도록 window 속성으로만 정의한다(최상위 const/let 금지).
 */
window.PM51_AIR_STS = window.PM51_AIR_STS || {
	AIRSTS01: { short: '요청', full: '요청' },
	AIRSTS02: { short: '진행중', full: '발권진행' },
	AIRSTS03: { short: '발권', full: '발권완료' },
	AIRSTS09: { short: '취소', full: '취소' }
};

window.pm51EnsureTripBadgeStyle = window.pm51EnsureTripBadgeStyle || function() {
	if (document.getElementById('pm51TripBadgeStyle')) return;
	var css = ''
		+ '.pm51-air-badge {'
		+ ' display: inline-block; flex-shrink: 0; margin-right: 3px; padding: 0 4px;'
		+ ' height: 14px; line-height: 13px; font-size: 9px; font-weight: 700;'
		+ ' border-radius: 3px; vertical-align: middle; cursor: pointer;'
		+ ' border: 1px solid rgba(0,0,0,0.15);'
		+ ' }\n'
		+ '.pm51-air-badge.air-sts-AIRSTS01 { background: #e3f2fd; color: #1565c0; border-color: #90caf9; }\n'
		+ '.pm51-air-badge.air-sts-AIRSTS02 { background: #fff3cd; color: #856404; border-color: #ffe082; }\n'
		+ '.pm51-air-badge.air-sts-AIRSTS03 { background: #d4edda; color: #155724; border-color: #a5d6a7; }\n'
		+ '.pm51-air-badge.air-sts-AIRSTS09 { background: #f8d7da; color: #721c24; border-color: #ef9a9a; }\n';
	var style = document.createElement('style');
	style.id = 'pm51TripBadgeStyle';
	style.type = 'text/css';
	style.appendChild(document.createTextNode(css));
	(document.head || document.getElementsByTagName('head')[0]).appendChild(style);
};

/*
 * opts.fullLabel : true면 상세명(airStsNm 우선) 표시, 기본은 짧은 라벨
 * opts.clickFn   : 클릭 시 호출할 전역 함수명(기본 'pm51OpenAirTicket')
 */
window.pm51AirBadgeHtml = window.pm51AirBadgeHtml || function(airStsCd, airStsNm, airReqNo, tripReqNo, opts) {
	if (!airStsCd) return '';
	opts = opts || {};
	window.pm51EnsureTripBadgeStyle();
	var sts = window.PM51_AIR_STS[airStsCd];
	var shortLabel = sts ? sts.short : (airStsNm || '');
	var fullLabel = airStsNm || (sts ? sts.full : '') || shortLabel;
	var clickFn = opts.clickFn || 'pm51OpenAirTicket';
	var safeAirNo = String(airReqNo || '').replace(/'/g, '');
	var safeTripNo = String(tripReqNo || '').replace(/'/g, '');
	return '<span class="pm51-air-badge air-sts-' + airStsCd + '" '
		+ 'onclick="event.stopPropagation(); event.preventDefault(); ' + clickFn + '(\'' + safeAirNo + '\', \'' + safeTripNo + '\');" '
		+ 'ondblclick="event.stopPropagation(); event.preventDefault();" '
		+ 'title="항공권 상태: ' + fullLabel + ' (클릭 시 항공권 상세)">✈ ' + (opts.fullLabel ? fullLabel : shortLabel) + '</span>';
};

window.pm51OpenAirTicket = window.pm51OpenAirTicket || function(airReqNo, tripReqNo, onClose) {
	if (!airReqNo && !tripReqNo) return;
	openModal('/static/html/user/pm/pm51/PM5104P01.html', 1500, 860, '항공권 발권 신청 / 비용관리', {
		airReqNo: airReqNo || '',
		tripReqNo: tripReqNo || '',
		pgmId: 'PM5104P01'
	}, function() {
		if (typeof onClose === 'function') onClose();
	});
};

window.pm51IsTempSaveAprvSts = window.pm51IsTempSaveAprvSts || function(aprvStsCd) {
	return aprvStsCd === 'APRVSTS00';
};

window.pm51TempSaveLabelHtml = window.pm51TempSaveLabelHtml || function() {
	return '<span class="label label-warning" style="font-size: 9px; padding: 1px 3px; margin-right: 2px;">임시저장</span>';
};
