/* =========================================================================
 * 업무 진행상태 배지 공통 렌더러 (AX5-Grid 셀 포맷터 공용)
 * 대상 화면: CM1001M01, CM1002M01, QM0101M01 등
 * ========================================================================= */
(function(window) {
	'use strict';

	function escapeAttr(str) {
		if (str === null || str === undefined) return '';
		return String(str)
			.replace(/&/g, '&amp;')
			.replace(/"/g, '&quot;')
			.replace(/</g, '&lt;')
			.replace(/>/g, '&gt;');
	}

	function resolveStatusStyle(label, statusCd) {
		var s = String(label || '').replace(/^\s+|\s+$/g, '');
		var cd = String(statusCd || '').replace(/^\s+|\s+$/g, '').toUpperCase();

		if (cd === 'ISSSTS01' || cd === 'REQST01' || s === '접수') {
			return 'background:#fdecea;color:#c62828;border:1px solid #f5c2c7;';
		}
		if (cd === 'ISSSTS03' || cd === 'REQST03' || s === '완료' || s === '조치완료') {
			return 'background:#e6f4ea;color:#1e7e34;border:1px solid #b7dfc2;';
		}
		if (cd === 'ISSSTS02' || cd === 'REQST02' || s === '진행' || s === '진행중' || s === '조치중' || s === '처리중') {
			return 'background:#e8f0fe;color:#1558d6;border:1px solid #bfd7fd;';
		}
		if (s === '일보' || s === '요청') {
			return 'background:#fff3e0;color:#c76200;border:1px solid #ffd8a8;';
		}
		if (cd === 'ISSSTS04' || s === '보류' || s.indexOf('진행상태') > -1) {
			return 'background:#fef7e0;color:#b06000;border:1px solid #fde293;';
		}
		return 'background:#eef2f7;color:#495057;border:1px solid #dbe2ea;';
	}

	window.formatProcessStatusBadge = function(val, statusCd) {
		var label = val === null || val === undefined ? '' : String(val).replace(/^\s+|\s+$/g, '');
		if (!label) return '';
		var tone = resolveStatusStyle(label, statusCd);
		return '<span style="display:inline-block;padding:1px 7px;line-height:16px;border-radius:10px;font-size:11px;font-weight:700;vertical-align:middle;white-space:nowrap;' +
			tone + '">' + escapeAttr(label) + '</span>';
	};
})(window);
