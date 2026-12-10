/*
 * 출장 여비(출장자 1인) 공용 요율·계산식 (출장여비규정 GIM-050-02)
 * 사용 화면: PM5101P01(출장신청서), PM5102P01(출장복명서)
 * 요율 변경 시 이 파일만 수정한다.
 * 모달이 여러 번 열려 재로드되어도 안전하도록 window 속성으로만 정의한다(최상위 const/let 금지).
 */
window.PM51_RATE = window.PM51_RATE || {
	domestic: {
		lodgingWeekday: 40000,
		lodgingWeekend: 50000,
		mealUnit: 12000,
		special: 10000
	},
	overseas: {
		lodging: { A: 120, B: 110, C: 100 },
		daily: [50, 40, 30],
		special: 15
	}
};

window.pm51RoundFx = window.pm51RoundFx || function(value) {
	var n = Number(value || 0);
	if (isNaN(n)) return 0;
	return Math.round(n * 100) / 100;
};

/*
 * 출장신청서 자동재계산(recalculatePaymentByTravelerGrid)의 출장자 1행 산식
 * row : { tripStDt('YYYY-MM-DD'|'YYYYMMDD'), nightCnt, eatCnt }
 * opts: { isDomestic: boolean, areaDiv: 'A'|'B'|'C'|'' }
 * 반환: { lodgingKrw, lodgingUsd, mealKrw, mealUsd, dailyKrw, dailyUsd }
 */
window.pm51CalcTravelerAutoExpense = window.pm51CalcTravelerAutoExpense || function(row, opts) {
	var rate = window.PM51_RATE;
	row = row || {};
	opts = opts || {};
	var nightCnt = Number(row.nightCnt || 0);
	var eatCnt = Number(row.eatCnt || 0);
	var result = { lodgingKrw: 0, lodgingUsd: 0, mealKrw: 0, mealUsd: 0, dailyKrw: 0, dailyUsd: 0 };

	if (opts.isDomestic) {
		var stDateStr = String(row.tripStDt || row.tripStDtm || '').replace(/[^0-9]/g, '').substring(0, 8);
		var start = (stDateStr.length === 8) ? moment(stDateStr, 'YYYYMMDD') : null;
		for (var night = 0; night < nightCnt; night++) {
			var nightDate = (start && start.isValid()) ? start.clone().add(night, 'days') : null;
			var isWeekend = nightDate && (nightDate.day() === 0 || nightDate.day() === 6);
			result.lodgingKrw += isWeekend ? rate.domestic.lodgingWeekend : rate.domestic.lodgingWeekday;
		}
		result.mealKrw = eatCnt * rate.domestic.mealUnit;
		result.dailyKrw = nightCnt * rate.domestic.special;
	} else {
		var areaDiv = opts.areaDiv;
		result.lodgingUsd = window.pm51RoundFx(nightCnt * (rate.overseas.lodging[areaDiv] || 0));
		result.mealUsd = window.pm51RoundFx(nightCnt * (rate.overseas.daily[{ A: 0, B: 1, C: 2 }[areaDiv]] || 0));
		result.dailyKrw = nightCnt * 15000;
	}
	return result;
};

/*
 * 출장복명서 일비 최종확정(calcActualDailyLodgingMeal)의 1인 산식
 * 회계 박수(acctNightCnt) 덮어쓰기는 호출측에서 row.nightCnt 에 반영해 넘긴다.
 * row : { nightCnt, eatCnt }
 * opts: { isDomestic: boolean, areaDiv: 'A'|'B'|'C'|'' }
 * 반환: { krw, usd }
 */
window.pm51CalcTravelerDailyFinal = window.pm51CalcTravelerDailyFinal || function(row, opts) {
	var rate = window.PM51_RATE;
	row = row || {};
	opts = opts || {};
	var nightCnt = Number(row.nightCnt || 0);
	var eatCnt = Number(row.eatCnt || 0);
	var mealKrw = 0, mealUsd = 0;
	if (opts.isDomestic) {
		mealKrw = eatCnt * rate.domestic.mealUnit;
	} else if (['A', 'B', 'C'].indexOf(opts.areaDiv) > -1) {
		mealUsd = nightCnt * rate.overseas.daily[{ A: 0, B: 1, C: 2 }[opts.areaDiv]];
	}
	var miscKrw = (isNaN(nightCnt) ? 0 : nightCnt) * (opts.isDomestic ? 10000 : 15000);
	return {
		krw: mealKrw + miscKrw,
		usd: window.pm51RoundFx(mealUsd)
	};
};

/*
 * 프로젝트별 출장조건 공용 옵션·인라인 셀렉트 렌더링 (PM5101P01 출장신청서 / PM5102P01 출장복명서 공용)
 */
window.PM51_TRIP_COND_OPTIONS = window.PM51_TRIP_COND_OPTIONS || [
	{ CD: '', NM: '선택' },
	{ CD: 'TRIPCOND01', NM: '유상' },
	{ CD: 'TRIPCOND02', NM: '무상' },
	{ CD: 'TRIPCOND99', NM: '기타' }
];

window.pm51GetTripCondLabel = window.pm51GetTripCondLabel || function(code) {
	var cd = String(code || '').trim();
	var opts = window.PM51_TRIP_COND_OPTIONS || [];
	for (var i = 0; i < opts.length; i++) {
		if (opts[i].CD === cd) {
			return cd ? opts[i].NM : '';
		}
	}
	return cd;
};

window.pm51BuildTripCondSelectHtml = window.pm51BuildTripCondSelectHtml || function(dindex, curVal, disabled, onchangeFnName) {
	var val = String(curVal || '').trim();
	var disabledAttr = disabled ? ' disabled' : '';
	var handler = onchangeFnName || 'onProjectTripCondChange';
	var opts = window.PM51_TRIP_COND_OPTIONS || [];
	var html = '<select class="project-trip-cond-sel" data-dindex="' + dindex + '"' + disabledAttr
		+ ' onclick="event.stopPropagation();" onmousedown="event.stopPropagation();" onchange="' + handler + '(this);">';
	for (var i = 0; i < opts.length; i++) {
		var selectedAttr = (opts[i].CD === val) ? ' selected' : '';
		html += '<option value="' + opts[i].CD + '"' + selectedAttr + '>' + opts[i].NM + '</option>';
	}
	html += '</select>';
	return html;
};

/*
 * PM51 공용: 프로젝트 목록(TB_PM51D03) 중 출장조건(tripCondCd)이 미선택된 첫 행을 찾는다.
 * 프로젝트가 0건(영업활동·업무협의·기타 등)이면 null을 반환한다.
 */
window.pm51FindMissingProjectTripCond = function(projectList) {
	if (!$.isArray(projectList) || projectList.length === 0) return null;
	for (var i = 0; i < projectList.length; i++) {
		var row = projectList[i] || {};
		if (!$.trim(row.tripCondCd || '')) {
			var label = $.trim(row.clntPjtNm || row.salesCd || row.ordrsNo || '') || ((i + 1) + '번째 프로젝트');
			return { index: i, row: row, label: label };
		}
	}
	return null;
};

/*
 * 파일첨부(#fileList_area / #airFileList_area) 펼침 시 모달 하단 스크롤 자동 이동 (PM5101P01 / PM5102P01 / PM5104P01 공용)
 * sticky footer 위에서 #fileAttachCnts가 펼쳐졌을 때 화면 아래로 밀린 영역이 모두 보이도록 스크롤을 이동한다.
 */
window.pm51BindFileAreaAutoScroll = function($popArea, areaId) {
	if (!$popArea || !$popArea.length) return;
	var selector = areaId
		? ('#' + areaId + ' #fileAttachTxt, #' + areaId + ' .file-attach-toggle')
		: '#fileList_area #fileAttachTxt, #airFileList_area #fileAttachTxt';
	function scrollToBottom() {
		var el = $popArea[0];
		if (el) {
			el.scrollTop = el.scrollHeight;
		}
		var $parentScroll = $popArea.closest('.ax5modal-body, [data-ax5modal-body], .modal-body');
		if ($parentScroll.length) {
			$parentScroll[0].scrollTop = $parentScroll[0].scrollHeight;
		}
	}
	$popArea.off('click.pm51FileScroll', selector)
		.on('click.pm51FileScroll', selector, function() {
			setTimeout(scrollToBottom, 50);
			setTimeout(scrollToBottom, 250);
		});
};

/*
 * 일반 저장(신청서/복명서) FormData에 첨부파일 및 권한체크 필수 메타데이터 추가 공용 함수
 * - 파일이 실제 첨부된 폴더(nodeId)를 우선 comonCd로 전송해, 첨부 후 루트(FILETREE) 등 타 폴더로 클릭 이동해도 권한 오류가 나지 않도록 보장한다.
 * - 대리/회계/타 법인 사용자가 저장할 때도 파일 권한체크가 실제 로그인 사용자(jwt.userId / jwt.coCd) 기준으로 수행되도록 fileUserId/fileCoCd를 함께 전달한다.
 * - 최대 용량 초과 시 경고 후 false 반환.
 */
window.pm51AppendFileUploadData = function(formData, opts) {
	opts = opts || {};
	var fileUploadArr = [];
	var totalFileSize = 0;
	var rawFiles = (typeof treeModule !== 'undefined' && typeof treeModule.getFileArr === 'function')
		? (treeModule.getFileArr() || []) : [];
	var deleteFileArr = (typeof treeModule !== 'undefined' && typeof treeModule.getDeleteFileArr === 'function')
		? (treeModule.getDeleteFileArr() || []) : [];

	$.each(rawFiles, function(idx, obj) {
		if (obj && obj.fileKey == 0) {
			formData.append('files', obj.file);
			if (obj.file && obj.file.size) {
				totalFileSize += obj.file.size;
			}
			var cloneObj = $.extend({}, obj);
			cloneObj.file = '';
			fileUploadArr.push(cloneObj);
		}
	});

	if (totalFileSize > 0) {
		var MAX_SIZE = 200 * 1024 * 1024;
		postAjaxSync('/admin/cm/cm08/getMaxFileSize', null, null, function(data) {
			if (data && data.resultCode == 200 && data.maxFileSize) {
				var mbStr = String(data.maxFileSize).toUpperCase().replace('MB', '').replace('GB', '').trim();
				var mbInt = parseInt(mbStr, 10);
				if (!isNaN(mbInt)) {
					if (String(data.maxFileSize).toUpperCase().indexOf('GB') > -1) {
						mbInt = mbInt * 1024;
					}
					MAX_SIZE = mbInt * 1024 * 1024;
				}
			}
		});
		if (totalFileSize >= MAX_SIZE) {
			var limitMb = Math.round(MAX_SIZE / (1024 * 1024));
			var attachMb = Math.round(totalFileSize / (1024 * 1024));
			alert('첨부파일 자료 용량이 많습니다. 한도:' + limitMb + 'MB < 첨부:' + attachMb + 'MB\n분리해서 업로드하세요!');
			return false;
		}
	}

	var selectedNodeId = (typeof opts.getComonCd === 'function') ? $.trim(opts.getComonCd() || '') : '';
	var attachedNodeId = (fileUploadArr[0] && $.trim(fileUploadArr[0].nodeId || '')) || '';
	var comonCd = attachedNodeId || selectedNodeId || 'FILETREE';
	var fileCoCd = (fileUploadArr[0] && $.trim(fileUploadArr[0].coCd || ''))
		|| (typeof jwt !== 'undefined' && jwt && jwt.coCd)
		|| 'GUN';
	var fileUserId = (typeof jwt !== 'undefined' && jwt && jwt.userId) || '';

	formData.set('comonCd', comonCd);
	formData.set('fileCoCd', fileCoCd);
	formData.set('fileUserId', fileUserId);
	formData.set('uploadFileArr', JSON.stringify(fileUploadArr));
	formData.set('deleteFileArr', JSON.stringify(deleteFileArr));
	return true;
};

/*
 * 파일트리 초기화 공용 함수 (PM5101P01 출장신청서 / PM5102P01 출장복명서 공용)
 * - 문서 상세 조회 이후 1회만 호출되도록 하여 더미 키 비동기 응답이 실제 파일 목록을 덮어쓰는 레이스 컨디션을 방지한다.
 * - 문서 법인코드(coCd)와 스코프 셀렉터($popArea)를 사용해 결재자 조회·2차 모달(원천문서 조회)에서도 정확히 조회한다.
 */
window.pm51InitFileTree = function(opts) {
	opts = opts || {};
	var $form = opts.$form && opts.$form.length ? opts.$form : $('#popForm');
	var $popArea = $form.closest('.popup_area');
	if (window.modalStack && modalStack.last() && modalStack.last().paramObj) {
		modalStack.last().paramObj.gridObj = undefined;
	}
	var docNo = $.trim(opts.docNo || '');
	var fileTrgtKey = $.trim($form.find('#fileTrgtKey').val() || '') || docNo;
	if (!fileTrgtKey) {
		fileTrgtKey = (opts.tempPrefix || 'PM51_') + moment().format('YYYYMMDDHHmmss');
	}
	$form.find('#fileTrgtKey').val(fileTrgtKey);

	var fileCoCd = $.trim(opts.coCd || '')
		|| (typeof jwt !== 'undefined' && jwt && jwt.coCd)
		|| $.trim($form.find('#coCd').val() || '')
		|| 'GUN';

	var areaId = opts.areaId || 'fileList_area';
	var treeSelector = opts.treeSelector || 'deptTreeOrdars';
	var gridSelector = opts.gridSelector || 'file-grid';
	($popArea.length ? $popArea.find('#' + areaId) : $('#' + areaId)).empty();
	var fileParam = {
		fileTrgtTyp: opts.fileTrgtTyp || 'PM5101P01',
		fileTrgtKey: fileTrgtKey,
		todoNo: docNo || fileTrgtKey,
		coCd: fileCoCd,
		userId: (typeof jwt !== 'undefined' && jwt && jwt.userId) || '',
		comonCd: 'FILETREE'
	};
	treeModule.initAll(treeSelector, gridSelector, 'FILETREE', fileParam, areaId, fileCoCd);
};

/*
 * 첨부파일만 단독 저장 공용 처리 (PM5101P01 출장신청서 / PM5102P01 출장복명서 공용)
 * 읽기전용/결재잠금 상태에서도 coCd·userId·pgmId·fileTrgtKey·comonCd 필수 파라미터가
 * 누락되거나 중복 전송되지 않도록 새 FormData에 명시적으로 구성해 /admin/cm/cm08/fileUpload를 호출한다.
 */
window.pm51SaveFileOnly = function(opts) {
	opts = opts || {};
	var $form = opts.$form && opts.$form.length ? opts.$form : $('#popForm');
	var docNo = $.trim(opts.docNo || '');
	if (!docNo) {
		alert(opts.emptyDocMsg || '문서 번호가 없습니다.');
		return;
	}

	var formData = new FormData();
	if (window.pm51AppendFileUploadData(formData, { getComonCd: opts.getComonCd }) === false) {
		return;
	}

	var uploadFileArr = [];
	var deleteFileArr = [];
	try { uploadFileArr = JSON.parse(formData.get('uploadFileArr') || '[]'); } catch (e) { uploadFileArr = []; }
	try { deleteFileArr = JSON.parse(formData.get('deleteFileArr') || '[]'); } catch (e2) { deleteFileArr = []; }
	if (uploadFileArr.length === 0 && deleteFileArr.length === 0) {
		alert('변경된 파일이 없습니다.');
		return;
	}

	var coCd = formData.get('fileCoCd')
		|| $.trim($form.find('#coCd').val() || '')
		|| 'GUN';
	var userId = formData.get('fileUserId') || $.trim($form.find('#userId').val() || '');
	var pgmId = $.trim($form.find('#pgmId').val() || '') || opts.defaultPgmId || '';
	var fileTrgtKey = $.trim($form.find('#fileTrgtKey').val() || '') || docNo;

	formData.set('userId', userId);
	formData.set('coCd', coCd);
	formData.set('pgmId', pgmId);
	formData.set('fileTrgtKey', fileTrgtKey);

	openProgress(true);
	filePostAjax('/admin/cm/cm08/fileUpload', formData, function(data) {
		openProgress(false);
		if (data && data.resultCode == 200) {
			alert('파일이 저장되었습니다.');
			$form.closest('.popup_area').find('#fileSaveBtn, #fileUpBtn').hide();
			if (typeof opts.onSuccess === 'function') {
				opts.onSuccess(data);
			}
		} else if (data && data.resultCode == 900) {
			alert(data.resultMessage);
		} else {
			alert('파일 저장 중 오류 발생: ' + ((data && data.resultMessage) || '알 수 없는 오류'));
		}
	});
};

/*
 * PM51 공통코드(SPECRTS14/SPECRTS15 등) CODE_ETC 사용자 ID 목록 조회 (단일 공용 헬퍼).
 * - jQuery 1.11.1 동적 모달 로딩 시 $(document).ready()가 파일 하단 var 초기화보다 먼저 실행되어
 *   `undefined !== null`로 오판하던 호이스팅 버그를 원천 차단한다.
 * - 백엔드 PM51SvcImpl.selectAcctMngApproverIds()(selectCodeInfo)와 동일하게 selectCodeInfo를
 *   우선 조회하고, 응답이 없으면 selectChildCodeList로 폴백해 USE_YN·대소문자 차이로 인한 누락을 방지한다.
 */
(function() {
	var specrtsIdsCache = {};

	function extractSpecrtsIdsFromText(codeEtc) {
		var raw = String(codeEtc || '').trim();
		if (!raw || raw.toLowerCase() === 'null') return [];
		var parts = raw.replace(/\s/g, '').split(',');
		var ids = [];
		for (var i = 0; i < parts.length; i++) {
			var id = String(parts[i] || '').trim();
			if (id) ids.push(id);
		}
		return ids;
	}

	window.pm51GetSpecrtsUserIds = function(codeId, forceRefresh) {
		var key = String(codeId || '').trim().toUpperCase();
		if (!key) return [];
		if (!forceRefresh && Object.prototype.hasOwnProperty.call(specrtsIdsCache, key)) {
			return specrtsIdsCache[key].slice();
		}

		var ids = [];
		var resolved = false;
		if (typeof postAjaxSync === 'function') {
			postAjaxSync('/admin/cm/cm05/selectCodeInfo', { codeId: key }, null, function(data) {
				var info = data && (data.codeInfo || data.result);
				if (info && typeof info === 'object') {
					resolved = true;
					var codeEtc = info.codeEtc || info.CODE_ETC || '';
					ids = ids.concat(extractSpecrtsIdsFromText(codeEtc));
				}
			});
			if (ids.length === 0) {
				postAjaxSync('/admin/cm/cm05/selectChildCodeList', { codeId: key }, null, function(data) {
					var list = (data && (data.childCodeList || data.resultList || data.result)) || [];
					if (Array.isArray(list)) {
						resolved = true;
						for (var i = 0; i < list.length; i++) {
							var item = list[i] || {};
							var codeEtc = item.codeEtc || item.CODE_ETC || '';
							ids = ids.concat(extractSpecrtsIdsFromText(codeEtc));
						}
					}
				});
			}
		}

		var dedup = [];
		var seen = {};
		for (var j = 0; j < ids.length; j++) {
			var norm = ids[j].toLowerCase();
			if (!seen[norm]) {
				seen[norm] = true;
				dedup.push(ids[j]);
			}
		}
		if (resolved) {
			specrtsIdsCache[key] = dedup;
		}
		return dedup.slice();
	};

	window.pm51CheckAccountingAuth = function(userId) {
		var loginId = String(
			(userId !== undefined && userId !== null ? userId : '')
			|| (typeof jwt !== 'undefined' && jwt && jwt.userId)
			|| ''
		).trim().toLowerCase();
		if (!loginId) return false;
		var ids = window.pm51GetSpecrtsUserIds('SPECRTS15');
		for (var i = 0; i < ids.length; i++) {
			if (String(ids[i] || '').trim().toLowerCase() === loginId) {
				return true;
			}
		}
		return false;
	};

	window.pm51ResetSpecrtsCache = function(codeId) {
		if (codeId) {
			delete specrtsIdsCache[String(codeId).trim().toUpperCase()];
		} else {
			specrtsIdsCache = {};
		}
	};
})();

/*
 * 출장신청서(PM5101P01) 회계팀 자금집행담당자(SPECRTS15) 권한 정책 단일 평가 함수.
 * SPECRTS15 등록자만 미지급(신청서/복명서 미지급) 건에 대해 상단 기본정보·프로젝트·출장자·자금 영역을
 * 수정할 수 있으며, applyEditPolicy / blockApprovalEntryEdit / 그리드 편집 가드 / payRmk 정책이
 * 서로 다른 조건식으로 어긋나 회귀가 재발하지 않도록 단일 진실 원천(Single Source of Truth)으로 관리한다.
 */
window.pm51EvalReqFinancePolicy = function(ctx) {
	ctx = ctx || {};
	var paid = !!ctx.paid;
	var rptExist = !!ctx.rptExist;
	var rptPaid = !!ctx.rptPaid;
	var financeLocked = paid || rptPaid;
	var isAccounting = !!ctx.isAccounting;
	var isMngPending = !!ctx.isMngPending;
	var isApprovalMode = !!ctx.isApprovalMode;
	var isMyPending = !!ctx.isMyPending;
	var generalApprovalDone = !!ctx.generalApprovalDone;
	var sequentialBlocked = !!ctx.sequentialBlocked;
	var hasCompletedMng = !!ctx.hasCompletedMng;
	var actionType = String(ctx.actionType || '');

	var isFinanceActor = isAccounting;
	var canFinanceManage = !financeLocked && isFinanceActor && actionType !== 'CHG';
	var canEditPayRemarksAndCurrency = canFinanceManage;
	var canEditTravelerAmounts = canFinanceManage;
	var canEditTravelerGridInPayMode = canFinanceManage;
	var canShowAutoCalc = canFinanceManage;
	var canShowFinanceSaveBtn = canFinanceManage;
	var canShowPayBtn = canFinanceManage && generalApprovalDone && !sequentialBlocked;
	var canShowMngApprovalLineBtns = canFinanceManage && !hasCompletedMng;
	var canEditCashierConfirm = isAccounting && !financeLocked;
	var bypassApprovalEntryLock = canFinanceManage || (isApprovalMode && isMyPending);

	return {
		paid: paid,
		rptExist: rptExist,
		rptPaid: rptPaid,
		financeLocked: financeLocked,
		isAccounting: isAccounting,
		isMngPending: isMngPending,
		isFinanceActor: isFinanceActor,
		generalApprovalDone: generalApprovalDone,
		canFinanceManage: canFinanceManage,
		canEditPayRemarksAndCurrency: canEditPayRemarksAndCurrency,
		canEditTravelerAmounts: canEditTravelerAmounts,
		canEditTravelerGridInPayMode: canEditTravelerGridInPayMode,
		canShowAutoCalc: canShowAutoCalc,
		canShowFinanceSaveBtn: canShowFinanceSaveBtn,
		canShowPayBtn: canShowPayBtn,
		canShowMngApprovalLineBtns: canShowMngApprovalLineBtns,
		canEditCashierConfirm: canEditCashierConfirm,
		bypassApprovalEntryLock: bypassApprovalEntryLock
	};
};

/*
 * 출장복명서(PM5102P01) 회계팀 자금집행담당자(SPECRTS15) 권한 정책 단일 평가 함수.
 */
window.pm51EvalRptFinancePolicy = function(ctx) {
	ctx = ctx || {};
	var actionType = String(ctx.actionType || '');
	var paid = !!ctx.paid;
	var isAccounting = !!ctx.isAccounting;
	var isMyPending = !!ctx.isMyPending;
	var generalApprovalDone = !!ctx.generalApprovalDone;
	var sequentialBlocked = !!ctx.sequentialBlocked;
	var hasAmDoc = !!ctx.hasAmDoc;

	var canFinanceManage = isAccounting && !paid && actionType !== 'C';
	var canEditArea2 = canFinanceManage;
	var canShowFinanceSaveBtn = canFinanceManage;
	var canShowPayBtn = canFinanceManage && generalApprovalDone && !sequentialBlocked;
	var canShowLineApproveBtn = isMyPending && !sequentialBlocked && !hasAmDoc;

	return {
		actionType: actionType,
		paid: paid,
		isAccounting: isAccounting,
		generalApprovalDone: generalApprovalDone,
		sequentialBlocked: sequentialBlocked,
		canFinanceManage: canFinanceManage,
		canEditArea2: canEditArea2,
		canShowFinanceSaveBtn: canShowFinanceSaveBtn,
		canShowPayBtn: canShowPayBtn,
		canShowLineApproveBtn: canShowLineApproveBtn
	};
};

/*
 * PM51 출장신청서/출장복명서 공용: AM 전자결재 문서 ID 조회.
 * fileTree.js / WB2001M01.html과 동일한 /user/am/am12/selectDocIdByBizKey 기준으로
 * AM 연동 문서 존재 여부를 판정한다.
 */
window.pm51LookupAmDocId = function(opts) {
	opts = opts || {};
	var erpBizKey = $.trim(opts.erpBizKey || '');
	if (!erpBizKey) return '';
	var docId = '';
	var searchParam = {
		erpBizKey: erpBizKey,
		todoKey: opts.todoKey || '',
		todoDiv2CodeId: opts.todoDiv2CodeId || '',
		coCd: opts.coCd || (typeof jwt !== 'undefined' && jwt && jwt.coCd) || 'GUN',
		histNo: opts.histNo || '',
		userId: (typeof jwt !== 'undefined' && jwt && jwt.userId) || ''
	};
	try {
		postAjaxSync('/user/am/am12/selectDocIdByBizKey', searchParam, null, function(res) {
			if (res && String(res.resultCode) === '200' && res.docId) {
				docId = String(res.docId);
			}
		});
	} catch (e) {
		console.warn('PM51 AM 전자결재 docId 조회 예외:', e);
	}
	return docId;
};

/*
 * PM51 공용: DB 기준으로 지정된 결재구분(todoDiv2CodeId)에서 미완료 최소 순번(sanctnSn) 조회.
 */
window.pm51GetActivePendingSnFromDb = function(docNo, todoDiv2CodeId) {
	if (!docNo || !todoDiv2CodeId) return null;
	var rows = [];
	postAjaxSync('/user/wb/wb20/selectGetApprovalList', { todoNo: docNo, todoDiv2CodeId: todoDiv2CodeId }, null, function(data) {
		rows = (data && data.resultList) ? data.resultList : [];
	});
	var minPendingSn = null;
	$.each(rows, function(idx, row) {
		if (row.gb === '공유' || row.todoDiv1CodeId === 'TODODIV10') return;
		if (row.sanctnSttus === 'Y' || (row.todoCfDt && $.trim(row.todoCfDt))) return;
		var sn = Number(row.sanctnSn || 0);
		if (!sn) return;
		if (minPendingSn === null || sn < minPendingSn) {
			minPendingSn = sn;
		}
	});
	return minPendingSn;
};

/*
 * PM51 공용: DB 기준으로 지정된 결재구분(todoDiv2CodeId)의 결재행이 모두 완료되었는지 판정.
 */
window.pm51IsApprovalFullyCompletedFromDb = function(docNo, todoDiv2CodeId) {
	if (!docNo || !todoDiv2CodeId) return false;
	var rows = [];
	postAjaxSync('/user/wb/wb20/selectGetApprovalList', { todoNo: docNo, todoDiv2CodeId: todoDiv2CodeId }, null, function(data) {
		rows = (data && data.resultList) ? data.resultList : [];
	});
	var approvalRows = $.grep(rows, function(r) { return r.gb === '결재' || r.todoDiv1CodeId === 'TODODIV20'; });
	if (approvalRows.length === 0) return false;
	var allDone = true;
	$.each(approvalRows, function(idx, row) {
		var isDone = $.trim(row.todoCfDt || '') || row.sanctnSttus === 'Y';
		if (!isDone) { allDone = false; return false; }
	});
	return allDone;
};

/*
 * PM51 공용: AM 전자결재 문서가 없는 레거시 건에 한해 다음 차례 결재자에게 결재요청 알림톡 발송.
 * AM 문서가 존재하는 건은 AM 백엔드 큐가 결재요청·완료 알림을 담당하므로 프론트 중복 발송을 차단한다.
 * opts: { docNo, coCd, genDiv2, mngDiv2, sendFn: function(todoDiv2CodeId, sanctnSn) }
 */
window.pm51SendLegacyNextApprovalKakao = function(opts) {
	opts = opts || {};
	if (!opts.docNo || typeof opts.sendFn !== 'function') return false;
	var amDocId = window.pm51LookupAmDocId({
		erpBizKey: opts.docNo,
		coCd: opts.coCd || (typeof jwt !== 'undefined' && jwt && jwt.coCd) || 'GUN'
	});
	if (amDocId) return false;

	var nextGenSn = window.pm51GetActivePendingSnFromDb(opts.docNo, opts.genDiv2);
	if (nextGenSn !== null) {
		opts.sendFn(opts.genDiv2, nextGenSn);
		return true;
	}
	if (opts.mngDiv2 && window.pm51IsApprovalFullyCompletedFromDb(opts.docNo, opts.genDiv2)) {
		var nextMngSn = window.pm51GetActivePendingSnFromDb(opts.docNo, opts.mngDiv2);
		if (nextMngSn !== null) {
			opts.sendFn(opts.mngDiv2, nextMngSn);
			return true;
		}
	}
	return false;
};

/*
 * 항공권 발권 담당자(SPECRTS21) 및 발권/비용 관리 권한(SPECRTS21 또는 SPECRTS15) 판정 공용 헬퍼.
 */
window.pm51CheckAirTicketHandler = function(userId) {
	var loginId = String(
		(userId !== undefined && userId !== null ? userId : '')
		|| (typeof jwt !== 'undefined' && jwt && jwt.userId)
		|| ''
	).trim().toLowerCase();
	if (!loginId) return false;
	var ids = typeof window.pm51GetSpecrtsUserIds === 'function'
		? window.pm51GetSpecrtsUserIds('SPECRTS21')
		: [];
	for (var i = 0; i < ids.length; i++) {
		if (String(ids[i] || '').trim().toLowerCase() === loginId) return true;
	}
	return false;
};

window.pm51CanManageAirTicketIssue = function(userId) {
	return window.pm51CheckAirTicketHandler(userId)
		|| (typeof window.pm51CheckAccountingAuth === 'function' && window.pm51CheckAccountingAuth(userId));
};

/*
 * 항공권 일정 표준 문자열 자동 조합 헬퍼
 * 예: 26년11월05일(목) 부산 07:45 - 싱가포르 - 첸나이(마드라스) 22:10
 * 출발/도착일이 다르면 도착일도 표기: 26년11월05일(목) 인천 10:50 - 방콕 - 첸나이 11월06일(금) 00:01
 */
window.pm51FormatAirItinerary = function(leg) {
	leg = leg || {};
	var weekDays = ['일', '월', '화', '수', '목', '금', '토'];
	function parseDtm(raw) {
		var d = String(raw || '').replace(/[^0-9]/g, '');
		if (d.length < 8) return null;
		var y = parseInt(d.substring(0, 4), 10);
		var m = parseInt(d.substring(4, 6), 10);
		var day = parseInt(d.substring(6, 8), 10);
		var hh = d.length >= 10 ? d.substring(8, 10) : '';
		var mm = d.length >= 12 ? d.substring(10, 12) : '';
		var dt = new Date(y, m - 1, day);
		if (isNaN(dt.getTime())) return null;
		return {
			y2: String(y).slice(-2),
			m2: (m < 10 ? '0' : '') + m,
			d2: (day < 10 ? '0' : '') + day,
			ymd: d.substring(0, 8),
			dow: weekDays[dt.getDay()],
			tm: (hh && mm) ? (hh + ':' + mm) : ''
		};
	}
	var dep = parseDtm(leg.depDtm);
	var arr = parseDtm(leg.arrDtm);
	var depPort = String(leg.depPort || '').trim();
	var viaPort = String(leg.viaPort || '').trim();
	var arrPort = String(leg.arrPort || '').trim();
	if (!dep && !depPort && !arrPort) return '';

	var parts = [];
	if (dep) {
		parts.push(dep.y2 + '년' + dep.m2 + '월' + dep.d2 + '일(' + dep.dow + ')');
	}
	var route = [];
	if (depPort) route.push(depPort + (dep && dep.tm ? ' ' + dep.tm : ''));
	if (viaPort) route.push(viaPort);
	if (arrPort) {
		var arrSuffix = '';
		if (arr) {
			if (!dep || arr.ymd !== dep.ymd) {
				arrSuffix += ' ' + arr.m2 + '월' + arr.d2 + '일(' + arr.dow + ')';
			}
			if (arr.tm) arrSuffix += ' ' + arr.tm;
		}
		route.push(arrPort + arrSuffix);
	}
	if (route.length > 0) parts.push(route.join(' - '));
	return parts.join(' ').trim();
};

/*
 * 항공권 처리상태 공통 배지 렌더링 (PM5101M01 / PM5104M01 동일 스타일 통일).
 */
window.pm51RenderAirStsBadge = function(stsCd, opts) {
	opts = opts || {};
	var sts = String(stsCd || '').trim();
	var suffix = opts.suffix || '';
	var extraAttr = opts.extraAttr || '';
	if (sts === 'AIRSTS01') return '<span class="label label-primary"' + extraAttr + '>요청' + suffix + '</span>';
	if (sts === 'AIRSTS02') return '<span class="label label-warning"' + extraAttr + '>발권진행' + suffix + '</span>';
	if (sts === 'AIRSTS03') return '<span class="label label-success"' + extraAttr + '>발권완료' + suffix + '</span>';
	if (sts === 'AIRSTS09') return '<span class="label label-danger"' + extraAttr + '>취소</span>';
	if (opts.fallbackNm) return '<span class="label label-default"' + extraAttr + '>' + opts.fallbackNm + '</span>';
	return '<span class="label label-default" style="background:#ccc;color:#555;">미신청</span>';
};

/*
 * 항공권 비용 행별 실질 상태 계산 및 배지 렌더링 (PM5104M01 / PM5104P01 공용).
 * - CANCEL 상계행 및 동일 (airReqNo, paxSeq, ticketNo)에 CANCEL 상계행이 존재하는 기존 발권행은 '취소'
 * - 취소되지 않은 CHANGE + AIRSTS03 행은 '재발행'
 * - 그 외는 마스터 상태(reqStsCd / defaultStsCd) 표시
 */
window.pm51EnrichAirCostRowStates = function(list, defaultStsCd) {
	var cancelledTicketMap = {};
	var cancelledPaxMap = {};
	$.each(list || [], function(_, r) {
		if (!r || r.ticketDiv !== 'CANCEL') return;
		var reqKey = (r.airReqNo || '') + '|' + (r.paxSeq || '');
		cancelledPaxMap[reqKey] = true;
		var tNo = $.trim(r.ticketNo || '');
		if (tNo) {
			cancelledTicketMap[reqKey + '|' + tNo] = true;
		}
	});
	$.each(list || [], function(_, r) {
		if (!r) return;
		// 저장 전 신규 추가 행(_isDraft)은 임시저장/발권완료 저장 시 확정되므로 상태를 임의로 바꾸지 않음
		if (r._isDraft) {
			r._isRowCancelled = false;
			r._isRowReissued = false;
			r._displayStsCd = '';
			r._displayStsNm = '작성중';
			r.rowCancelPaxNms = '';
			r.rowCancelRsn = '';
			return;
		}
		var baseSts = r.reqStsCd || defaultStsCd || '';
		var reqKey = (r.airReqNo || '') + '|' + (r.paxSeq || '');
		var tNo = $.trim(r.ticketNo || '');
		var hasSameTicketCancel = tNo ? !!cancelledTicketMap[reqKey + '|' + tNo] : !!cancelledPaxMap[reqKey];
		var isChangeRow = (r.ticketDiv === 'CHANGE');
		var isRowCancelled = (r.ticketDiv === 'CANCEL')
			|| (!isChangeRow && (baseSts === 'AIRSTS09' || hasSameTicketCancel));
		// 재발행은 해당 탑승자에게 취소(CANCEL) 이력이 존재하고, 취소되지 않은 신규 발권완료 행일 때만 인정
		var isRowReissued = !isRowCancelled && baseSts === 'AIRSTS03' && !!cancelledPaxMap[reqKey];
		var displayStsCd = isRowCancelled
			? 'AIRSTS09'
			: (isChangeRow && baseSts === 'AIRSTS09' ? 'AIRSTS02' : baseSts);
		r._isRowCancelled = isRowCancelled;
		r._isRowReissued = isRowReissued;
		r._displayStsCd = displayStsCd;
		r._displayStsNm = isRowCancelled ? '취소' : (isRowReissued ? '재발행' : (displayStsCd === 'AIRSTS02' && baseSts === 'AIRSTS09' ? '발권진행' : (r.reqStsNm || '')));
		r.rowCancelPaxNms = isRowCancelled ? (r.cancelPaxNms || '') : '';
		r.rowCancelRsn = isRowCancelled ? (r.cancelRsn || '') : '';
	});
	return list;
};

window.pm51RenderAirCostRowStsBadge = function(item, allRows, defaultStsCd) {
	if (!item) return '';
	if (item._isDraft) {
		return '<span class="label label-default" style="background:#999;">작성중</span>';
	}
	if (item._displayStsCd === undefined && Array.isArray(allRows)) {
		window.pm51EnrichAirCostRowStates(allRows, defaultStsCd);
	}
	var sts = item._displayStsCd || item.reqStsCd || defaultStsCd || '';
	var badge;
	if (item._isRowReissued) {
		badge = '<span class="label label-info" style="background:#1f7a4c;">재발행</span>';
	} else {
		badge = window.pm51RenderAirStsBadge(sts, { fallbackNm: item._displayStsNm || item.reqStsNm || '' });
	}
	if (item._isRowCancelled && (item.cancelPaxNms || item.cancelRsn)) {
		var tip = (item.cancelPaxNms ? '취소대상: ' + item.cancelPaxNms : '')
			+ (item.cancelRsn ? (item.cancelPaxNms ? ' / ' : '') + '사유: ' + item.cancelRsn : '');
		var safeTip = String(tip).replace(/"/g, '&quot;');
		return '<span title="' + safeTip + '">' + badge + '</span>';
	}
	return badge;
};

/*
 * 개인별 여권/비자 만료 계산 및 항공권 크로스체크 공용 헬퍼 (PM5105M01 / PM5104P01 공용).
 */
window.pm51ParseYmdDate = function(raw) {
	var s = $.trim(String(raw == null ? '' : raw));
	if (!s) return null;
	var m = s.match(/^(\d{4})[-./]?(\d{2})[-./]?(\d{2})/);
	if (!m) return null;
	var y = Number(m[1]), mo = Number(m[2]), d = Number(m[3]);
	if (mo < 1 || mo > 12 || d < 1 || d > 31) return null;
	var dt = new Date(y, mo - 1, d);
	if (isNaN(dt.getTime()) || dt.getFullYear() !== y || dt.getMonth() !== (mo - 1) || dt.getDate() !== d) return null;
	return dt;
};

window.pm51CalcPassportRemain = function(expDtRaw, refDate) {
	var expDt = window.pm51ParseYmdDate(expDtRaw);
	if (!expDt) return { status: 'NONE', text: '', days: null };
	var base = refDate instanceof Date ? new Date(refDate.getFullYear(), refDate.getMonth(), refDate.getDate()) : new Date();
	base.setHours(0, 0, 0, 0);
	var diffDays = Math.floor((expDt.getTime() - base.getTime()) / 86400000);
	if (diffDays <= 0) {
		return { status: 'EXPIRED', text: '만료', days: diffDays };
	}
	// [연-월-일] 계산
	var y = expDt.getFullYear() - base.getFullYear();
	var m = expDt.getMonth() - base.getMonth();
	var d = expDt.getDate() - base.getDate();
	if (d < 0) {
		m -= 1;
		var prevMonthLastDay = new Date(expDt.getFullYear(), expDt.getMonth(), 0).getDate();
		d += prevMonthLastDay;
	}
	if (m < 0) {
		y -= 1;
		m += 12;
	}
	var yy = y < 10 ? ('0' + y) : String(y);
	var txt = yy + '-' + m + '-' + d;
	var koParts = [];
	if (y > 0) koParts.push(y + '년');
	if (m > 0) koParts.push(m + '개월');
	if (d > 0 || koParts.length === 0) koParts.push(d + '일');
	var labelKo = koParts.join(' ');
	var warnLimit = new Date(base.getFullYear(), base.getMonth() + 6, base.getDate());
	var st = expDt.getTime() < warnLimit.getTime() ? 'WARN6M' : 'OK';
	return { status: st, text: txt, labelKo: labelKo, days: diffDays };
};

window.pm51EvalVisaField = function(rawVal, warnDays, refDate) {
	var s = $.trim(String(rawVal == null ? '' : rawVal));
	if (!s) return { status: 'NONE', text: '', days: null };
	var expDt = window.pm51ParseYmdDate(s);
	if (!expDt) {
		return { status: 'HOLD', text: s, days: null };
	}
	var base = refDate instanceof Date ? new Date(refDate.getFullYear(), refDate.getMonth(), refDate.getDate()) : new Date();
	base.setHours(0, 0, 0, 0);
	var diffDays = Math.floor((expDt.getTime() - base.getTime()) / 86400000);
	var norm = expDt.getFullYear() + '-' + String(expDt.getMonth() + 1).padStart(2, '0') + '-' + String(expDt.getDate()).padStart(2, '0');
	if (diffDays <= 0) return { status: 'EXPIRED', text: norm, days: diffDays };
	if (diffDays <= (warnDays || 14)) return { status: 'WARN', text: norm, days: diffDays };
	return { status: 'OK', text: norm, days: diffDays };
};

window.pm51CrossCheckPassportVisa = function(pax, pvRecord, nationNm, depDtmRaw) {
	if (!pvRecord) {
		return { level: 'NONE', label: '미등록', detail: '개인별 여권/비자 미등록 (PM5105에서 등록 필요)' };
	}
	// 기준일: 출발일이 오늘 이후(미래)면 출발일 기준, 과거/오늘/미입력이면 오늘 기준
	var today = new Date();
	today.setHours(0, 0, 0, 0);
	var depDate = window.pm51ParseYmdDate(depDtmRaw);
	var useDepRef = !!(depDate && depDate.getTime() > today.getTime());
	var refDate = useDepRef ? depDate : today;
	var refLabel = useDepRef
		? ('출발일(' + depDate.getFullYear() + '-' + String(depDate.getMonth() + 1).padStart(2, '0') + '-' + String(depDate.getDate()).padStart(2, '0') + ') 기준')
		: '오늘 기준';
	var pp = window.pm51CalcPassportRemain(pvRecord.passportExpDt, refDate);
	var issues = [];
	var level = 'OK';
	function escalate(lv, msg) {
		issues.push(msg);
		if (lv === 'ERR' || (lv === 'WARN' && level === 'OK')) level = lv;
	}
	if (pp.status === 'NONE') {
		escalate('WARN', '여권만료일 미입력');
	} else if (pp.status === 'EXPIRED') {
		escalate('ERR', '여권 만료(' + (pvRecord.passportExpDt || '') + ')');
	} else if (pp.status === 'WARN6M') {
		escalate('ERR', '여권 6개월 미만(' + refLabel + ' 잔여 ' + (pp.labelKo || pp.text) + ')');
	}

	var n = String(nationNm || '').toUpperCase();
	var isUS = /미국|US|USA|알라바마|조지아|서배너|애틀랜타|텍사스|디트로이트|오하이오|미시간/.test(n);
	var isCN = /중국|CN|CHINA|상해|북경|베이징|심천|광저우|청도|소주/.test(n);
	var isIN = /인도|INDIA|첸나이|델리|푸네|뭄바이|하이데라바드/.test(n);
	var isTR = /터키|튀르키예|TURKEY|이스탄불|앙카라/.test(n);

	if (isUS) {
		var esta = window.pm51EvalVisaField(pvRecord.usEstaExpDt, 14, refDate);
		var b1b2 = window.pm51EvalVisaField(pvRecord.usB1b2ExpDt, 90, refDate);
		if (b1b2.status === 'OK' || esta.status === 'OK') {
			// 둘 중 하나 유효하면 통과
		} else if (b1b2.status === 'WARN' || esta.status === 'WARN') {
			escalate('WARN', '미국 비자(ESTA/B1B2) 만료 임박');
		} else {
			var usMsg = '미국 비자(ESTA/B1B2) 없음/만료';
			if (b1b2.status === 'HOLD') usMsg = '미국 B1B2 ' + b1b2.text;
			escalate('ERR', usMsg);
		}
	} else if (isCN) {
		var cn = window.pm51EvalVisaField(pvRecord.cnVisaExpDt, 30, refDate);
		if (cn.status === 'EXPIRED' || cn.status === 'NONE' || cn.status === 'HOLD') escalate('ERR', '중국비자 ' + (cn.text || '미등록/만료'));
		else if (cn.status === 'WARN') escalate('WARN', '중국비자 1개월 이내 임박(' + cn.text + ')');
	} else if (isIN) {
		var ind = window.pm51EvalVisaField(pvRecord.inVisaExpDt, 14, refDate);
		if (ind.status === 'EXPIRED' || ind.status === 'NONE' || ind.status === 'HOLD') escalate('ERR', '인도비자 ' + (ind.text || '미등록/만료'));
		else if (ind.status === 'WARN') escalate('WARN', '인도비자 2주 이내 임박(' + ind.text + ')');
	} else if (isTR) {
		var tr = window.pm51EvalVisaField(pvRecord.trVisaExpDt, 14, refDate);
		if (tr.status === 'EXPIRED' || tr.status === 'NONE' || tr.status === 'HOLD') escalate('ERR', '튀르키예비자 ' + (tr.text || '미등록/만료'));
		else if (tr.status === 'WARN') escalate('WARN', '튀르키예비자 만료 임박(' + tr.text + ')');
	}

	if (level === 'OK') {
		return {
			level: 'OK',
			label: '정상',
			refDate: refDate,
			refLabel: refLabel,
			detail: '여권 유효(' + refLabel + ' 잔여 ' + (pp.labelKo || pp.text) + ') 및 비자 정상'
		};
	}
	return {
		level: level,
		label: level === 'ERR' ? '확인필요' : '임박',
		refDate: refDate,
		refLabel: refLabel,
		detail: issues.join(' / ')
	};
};

/*
 * AX5-Grid 공용 클립보드(Ctrl+C / Ctrl+V / Ctrl+X) 바인더 (PM5101P01 / PM5102P01 공용).
 * - colGroup의 editor 및 editor.disabled(item 컨텍스트)를 자동 존중해 화면별 잠금 정책과 100% 일치시킨다.
 * - 단일 셀 클릭 및 다중 셀 드래그 선택(selectedColumn), 엑셀 TSV 붙여넣기를 모두 지원한다.
 */
window.pm51BindGridClipboard = function(opts) {
	opts = opts || {};
	var ns = opts.namespace || '.pm51Clip';
	var rootSelector = opts.rootSelector || '#popForm';
	var grids = opts.grids || {};
	var activeGridName = null;
	var clickPos = {};

	// 복사 피드백용 스타일 1회 주입
	if (!document.getElementById('pm51ClipStyle')) {
		var styleEl = document.createElement('style');
		styleEl.id = 'pm51ClipStyle';
		styleEl.textContent = '.pm51-cell-copied { outline: 2px dashed #337ab7 !important; outline-offset: -2px; background-color: rgba(51, 122, 183, 0.08) !important; }';
		document.head.appendChild(styleEl);
	}

	function getRoot() {
		var $r = $(rootSelector);
		if (!$r.length) return $();
		var $pop = $r.closest('.popup_area');
		return $pop.length ? $pop : $r;
	}

	function isEditingInput() {
		var el = document.activeElement;
		if (!el) return false;
		var tag = el.tagName;
		if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || el.isContentEditable) {
			return $(el).is(':visible');
		}
		return false;
	}

	function copyText(text) {
		if (text == null) return;
		var prevEl = document.activeElement;
		var tmpTa = document.createElement('textarea');
		tmpTa.value = text;
		tmpTa.style.cssText = 'position:fixed;left:-9999px;top:0;opacity:0;';
		document.body.appendChild(tmpTa);
		tmpTa.select();
		var copied = false;
		try { copied = document.execCommand('copy'); } catch (e) { copied = false; }
		document.body.removeChild(tmpTa);
		if (prevEl && prevEl.focus) { try { prevEl.focus(); } catch (e2) {} }
		if (!copied && navigator.clipboard && navigator.clipboard.writeText) {
			navigator.clipboard.writeText(text).catch(function() {});
		}
	}

	function resolveGridContext() {
		var $root = getRoot();
		if (!$root.length) return null;
		// 1) 다중 셀 드래그 선택(selectedColumn)이 있는 그리드 최우선
		for (var name in grids) {
			if (!grids.hasOwnProperty(name)) continue;
			var g = grids[name].getGrid && grids[name].getGrid();
			if (g && g.selectedColumn && Object.keys(g.selectedColumn).length > 1) {
				return { name: name, meta: grids[name], grid: g, $root: $root };
			}
		}
		// 2) 최근 클릭한 그리드
		if (activeGridName && grids[activeGridName]) {
			var g2 = grids[activeGridName].getGrid && grids[activeGridName].getGrid();
			if (g2) return { name: activeGridName, meta: grids[activeGridName], grid: g2, $root: $root };
		}
		// 3) focused 그리드 fallback
		for (var name2 in grids) {
			if (!grids.hasOwnProperty(name2)) continue;
			var g3 = grids[name2].getGrid && grids[name2].getGrid();
			if (g3 && g3.focused) return { name: name2, meta: grids[name2], grid: g3, $root: $root };
		}
		return null;
	}

	function getVisibleCols(grid) {
		var cols = grid.colGroup || [];
		var res = [];
		for (var i = 0; i < cols.length; i++) {
			var c = cols[i];
			if (c && c.key && !c.hidden) {
				res.push({ colIndex: i, key: c.key, col: c });
			}
		}
		return res;
	}

	function getSelectionCells(ctx) {
		var cells = [];
		var selMap = (ctx.grid && ctx.grid.selectedColumn) || {};
		for (var k in selMap) {
			if (selMap.hasOwnProperty(k) && selMap[k]) {
				var c = selMap[k];
				if (c.dindex !== undefined && c.colIndex !== undefined) {
					cells.push({ dindex: Number(c.dindex), colIndex: Number(c.colIndex) });
				}
			}
		}
		if (cells.length === 0) {
			var pos = clickPos[ctx.name];
			if (pos && pos.dindex !== undefined && pos.colIndex !== undefined) {
				cells.push({ dindex: Number(pos.dindex), colIndex: Number(pos.colIndex) });
			}
		}
		return cells;
	}

	function isCellEditable(ctx, colObj, item) {
		if (!colObj || !colObj.key) return false;
		if (ctx.meta.readOnly) return false;
		if (typeof ctx.meta.isLocked === 'function' && ctx.meta.isLocked()) return false;
		var readonlyKeys = ctx.meta.readonlyKeys || [];
		if (readonlyKeys.indexOf(colObj.key) > -1) return false;
		if (typeof ctx.meta.isKeyLocked === 'function' && ctx.meta.isKeyLocked(colObj.key, item)) return false;

		var editableKeys = ctx.meta.editableKeys || [];
		if (!colObj.editor && editableKeys.indexOf(colObj.key) === -1) return false;
		if (colObj.editor && colObj.editor.disabled !== undefined) {
			if (typeof colObj.editor.disabled === 'function') {
				if (colObj.editor.disabled.call({ item: item || {}, key: colObj.key })) return false;
			} else if (colObj.editor.disabled) {
				return false;
			}
		}
		return true;
	}

	function parseCellValue(ctx, colObj, rawVal) {
		var s = rawVal == null ? '' : String(rawVal);
		var trimmed = $.trim(s);
		var selectMap = ctx.meta.selectMap || {};
		var optsList = selectMap[colObj.key];
		if (!optsList && colObj.editor && colObj.editor.type === 'select' && colObj.editor.config && colObj.editor.config.options) {
			optsList = colObj.editor.config.options;
		}
		if (optsList && Array.isArray(optsList)) {
			var valKey = (colObj.editor && colObj.editor.config && colObj.editor.config.columnKeys && colObj.editor.config.columnKeys.optionValue) || 'CD';
			var txtKey = (colObj.editor && colObj.editor.config && colObj.editor.config.columnKeys && colObj.editor.config.columnKeys.optionText) || 'NM';
			for (var i = 0; i < optsList.length; i++) {
				var o = optsList[i];
				if (!o) continue;
				if (String(o[valKey] || o.CD || o.value || '') === trimmed || String(o[txtKey] || o.NM || o.text || '') === trimmed) {
					return o[valKey] !== undefined ? o[valKey] : (o.CD !== undefined ? o.CD : o.value);
				}
			}
			return trimmed;
		}
		var numericKeys = ctx.meta.numericKeys || [];
		if ((colObj.editor && colObj.editor.type === 'number') || numericKeys.indexOf(colObj.key) > -1) {
			var n = Number(trimmed.replace(/[^0-9.-]/g, ''));
			return isNaN(n) ? 0 : n;
		}
		return s;
	}

	function buildTsv(ctx, cells) {
		if (!cells || !cells.length) return '';
		var list = ctx.grid.getList() || [];
		var colGroup = ctx.grid.colGroup || [];
		var $gridEl = ctx.$root.find('[data-ax5grid="' + ctx.name + '"]');
		var rowIdxs = [], rowSeen = {}, colIdxs = [], colSeen = {};
		for (var i = 0; i < cells.length; i++) {
			var r = cells[i].dindex, c = cells[i].colIndex;
			if (!rowSeen[r]) { rowSeen[r] = true; rowIdxs.push(r); }
			if (!colSeen[c]) { colSeen[c] = true; colIdxs.push(c); }
		}
		rowIdxs.sort(function(a, b) { return a - b; });
		colIdxs.sort(function(a, b) { return a - b; });

		var lines = [];
		for (var ri = 0; ri < rowIdxs.length; ri++) {
			var rowIdx = rowIdxs[ri];
			var item = list[rowIdx] || {};
			var vals = [];
			for (var ci = 0; ci < colIdxs.length; ci++) {
				var colIdx = colIdxs[ci];
				var colObj = colGroup[colIdx];
				var key = colObj && colObj.key;
				if (!key) { vals.push(''); continue; }
				if (typeof ctx.meta.formatCopy === 'function') {
					vals.push(String(ctx.meta.formatCopy(key, item[key], item) || ''));
				} else {
					var $td = $gridEl.find('td[data-ax5grid-data-index="' + rowIdx + '"][data-ax5grid-column-colindex="' + colIdx + '"]');
					var txt = $td.length ? $.trim($td.text()) : (item[key] == null ? '' : String(item[key]));
					vals.push(txt);
				}
			}
			lines.push(vals.join('\t'));
		}
		return lines.join('\n');
	}

	function flashCells(ctx, cells) {
		var $gridEl = ctx.$root.find('[data-ax5grid="' + ctx.name + '"]');
		$gridEl.find('.pm51-cell-copied').removeClass('pm51-cell-copied');
		for (var i = 0; i < cells.length; i++) {
			$gridEl.find('td[data-ax5grid-data-index="' + cells[i].dindex + '"][data-ax5grid-column-colindex="' + cells[i].colIndex + '"]')
				.addClass('pm51-cell-copied');
		}
		setTimeout(function() {
			$gridEl.find('.pm51-cell-copied').removeClass('pm51-cell-copied');
		}, 700);
	}

	function clearCells(ctx, cells) {
		var list = ctx.grid.getList() || [];
		var colGroup = ctx.grid.colGroup || [];
		var touched = {};
		var anyChanged = false;
		for (var i = 0; i < cells.length; i++) {
			var r = cells[i].dindex, c = cells[i].colIndex;
			var item = list[r];
			var colObj = colGroup[c];
			if (!item || !isCellEditable(ctx, colObj, item)) continue;
			var numericKeys = ctx.meta.numericKeys || [];
			var emptyVal = ((colObj.editor && colObj.editor.type === 'number') || numericKeys.indexOf(colObj.key) > -1) ? 0 : '';
			ctx.grid.setValue(r, colObj.key, emptyVal);
			if (!touched[r]) touched[r] = [];
			touched[r].push(colObj.key);
			anyChanged = true;
		}
		if (anyChanged) {
			if (typeof ctx.meta.afterRowChange === 'function') {
				for (var rk in touched) {
					if (touched.hasOwnProperty(rk)) ctx.meta.afterRowChange(ctx.grid, Number(rk), touched[rk]);
				}
			}
			if (typeof ctx.meta.afterPaste === 'function') ctx.meta.afterPaste(ctx.grid, touched);
			ctx.grid.repaint();
		}
	}

	function pasteCells(ctx, pasteText) {
		var normalized = String(pasteText || '').replace(/\r\n/g, '\n').replace(/\r/g, '\n');
		if (normalized.charAt(normalized.length - 1) === '\n') normalized = normalized.slice(0, -1);
		if (!normalized) return;

		var rows = normalized.split('\n').map(function(line) { return line.split('\t'); });
		var visibleCols = getVisibleCols(ctx.grid);
		if (!visibleCols.length) return;

		var pos = clickPos[ctx.name];
		if (!pos) {
			var selCells = getSelectionCells(ctx);
			pos = selCells.length ? selCells[0] : { dindex: 0, colIndex: visibleCols[0].colIndex };
		}
		var startRow = Math.max(0, Number(pos.dindex || 0));
		var startVisIdx = 0;
		for (var v = 0; v < visibleCols.length; v++) {
			if (visibleCols[v].colIndex === Number(pos.colIndex)) {
				startVisIdx = v;
				break;
			}
		}

		var list = ctx.grid.getList() || [];
		var touched = {};
		var anyChanged = false;
		for (var ri = 0; ri < rows.length; ri++) {
			var targetRow = startRow + ri;
			if (targetRow >= list.length) break;
			var item = list[targetRow];
			var cols = rows[ri];
			for (var ci = 0; ci < cols.length; ci++) {
				var visCol = visibleCols[startVisIdx + ci];
				if (!visCol) break;
				if (!isCellEditable(ctx, visCol.col, item)) continue;
				var val = parseCellValue(ctx, visCol.col, cols[ci]);
				ctx.grid.setValue(targetRow, visCol.key, val);
				if (!touched[targetRow]) touched[targetRow] = [];
				touched[targetRow].push(visCol.key);
				anyChanged = true;
			}
		}
		if (anyChanged) {
			if (typeof ctx.meta.afterRowChange === 'function') {
				for (var rk in touched) {
					if (touched.hasOwnProperty(rk)) ctx.meta.afterRowChange(ctx.grid, Number(rk), touched[rk]);
				}
			}
			if (typeof ctx.meta.afterPaste === 'function') ctx.meta.afterPaste(ctx.grid, touched);
			ctx.grid.repaint();
		}
	}

	var $rootInit = getRoot();
	$rootInit.off('mousedown' + ns).on('mousedown' + ns, function(e) {
		var matched = null;
		for (var name in grids) {
			if (!grids.hasOwnProperty(name)) continue;
			var $g = $(e.target).closest('[data-ax5grid="' + name + '"]');
			if ($g.length) {
				matched = name;
				var $td = $(e.target).closest('td[data-ax5grid-data-index][data-ax5grid-column-colindex]');
				if ($td.length) {
					clickPos[name] = {
						dindex: Number($td.attr('data-ax5grid-data-index')),
						colIndex: Number($td.attr('data-ax5grid-column-colindex')),
						key: $td.attr('data-ax5grid-column-key') || ''
					};
				}
				break;
			}
		}
		activeGridName = matched;
	});

	$(document).off(ns);

	$(document).on('keydown' + ns, function(e) {
		if (!getRoot().length) {
			$(document).off(ns);
			return;
		}
		if (!(e.ctrlKey || e.metaKey)) return;
		if (e.which !== 67 && e.which !== 88) return;
		if (isEditingInput()) return;

		var ctx = resolveGridContext();
		if (!ctx) return;
		var cells = getSelectionCells(ctx);
		if (!cells.length) return;

		e.preventDefault();
		e.stopPropagation();
		var tsv = buildTsv(ctx, cells);
		copyText(tsv);
		if (e.which === 88) {
			clearCells(ctx, cells);
		}
		flashCells(ctx, cells);
	});

	$(document).on('paste' + ns, function(e) {
		if (!getRoot().length) {
			$(document).off(ns);
			return;
		}
		if (isEditingInput()) return;
		if (typeof opts.skipPasteIf === 'function' && opts.skipPasteIf(e)) return;

		var ctx = resolveGridContext();
		if (!ctx || ctx.meta.readOnly) return;

		var clipboardData = (e.originalEvent && e.originalEvent.clipboardData) || window.clipboardData;
		var pasteText = clipboardData ? clipboardData.getData('text') : '';
		if (!pasteText) return;

		e.preventDefault();
		pasteCells(ctx, pasteText);
	});
};

/*
 * 모바일 출장신청서(PM5101P01_M) / 출장복명서(PM5102P01_M) 공통 헬퍼:
 * 1) 출장자 직원/외주 구분 배지 + 소속 + 성명 + 직급 포맷
 * 2) 결재선 현황 이름 뒤 연락(Teams 채팅/전화) 아이콘 생성
 * 3) 하단 결재 처리 테이블(#appLine) 결재자 뒤 연락 아이콘 제거
 */
window.pm51EscapeHtml = function(val) {
	return String(val == null ? '' : val)
		.replace(/&/g, '&amp;')
		.replace(/</g, '&lt;')
		.replace(/>/g, '&gt;')
		.replace(/"/g, '&quot;')
		.replace(/'/g, '&#39;');
};

window.pm51IsOutSrcTraveler = function(row) {
	if (!row) return false;
	var uid = String(row.userId || '').trim();
	var outSrc = String(row.outSrcYn || '').trim();
	var dept = String(row.deptNm || '').trim();
	return outSrc === '외주' || outSrc.toUpperCase() === 'Y' || dept === '외주' || uid.indexOf('OUTSRC') === 0;
};

window.pm51FormatMobileTravelerLabel = function(row) {
	row = row || {};
	var isOutSrc = window.pm51IsOutSrcTraveler(row);
	var badgeHtml = isOutSrc
		? '<span style="color:#d9534f; font-weight:bold;">[외주]</span>'
		: '<span style="color:#337ab7; font-weight:bold;">[직원]</span>';
	var deptNm = $.trim(row.deptNm || '');
	var userNm = $.trim(row.userNm || row.userId || '');
	var posNm = $.trim(row.positionNm || '');
	var parts = [badgeHtml];
	if (deptNm && !(isOutSrc && deptNm === '외주')) {
		parts.push(window.pm51EscapeHtml(deptNm));
	}
	if (userNm) {
		parts.push(window.pm51EscapeHtml(userNm));
	}
	if (posNm) {
		parts.push(window.pm51EscapeHtml(posNm));
	}
	return parts.join(' ');
};

window.pm51BuildApprovalContactIcons = function(userId, userName) {
	var uid = $.trim(String(userId || ''));
	if (!uid || typeof buildTeamsChatBtnHtml !== 'function') return '';
	var unm = $.trim(String(userName || ''));
	return buildTeamsChatBtnHtml(uid, unm);
};

window.pm51StripApprovalWidgetContactIcons = function(rootSelector) {
	var $root = $(rootSelector || '#approval_area');
	if (!$root.length) return;
	$root.find('#appLine .gbs-teams-chat-btn, #appLine .gbs-phone-call-btn, #appLine .gbs-teams-chat-slot, #appLine .gbs-phone-call-slot').remove();
};

// 모바일 출장신청서(PM5101P01_M) / 출장복명서(PM5102P01_M) 공통 출장자 테이블 렌더링 (프로젝트 테이블과 동일한 .project_table 톤앤매너)
window.pm51RenderMobileTravelerTable = function(travelerList, opts) {
	opts = opts || {};
	if (!travelerList || travelerList.length === 0) {
		return '-';
	}
	var fmtDate = typeof opts.formatDate === 'function' ? opts.formatDate : function(v) { return String(v || ''); };
	var sep = opts.periodSeparator !== undefined ? opts.periodSeparator : ' ~ ';
	var periodHeader = opts.periodHeader || '출장기간';
	var fallbackSt = opts.fallbackStDtm || '';
	var fallbackEd = opts.fallbackEdDtm || '';

	var html = '<table class="project_table">';
	html += '<colgroup><col width="14%"><col width="24%"><col width="24%"><col width="38%"></colgroup>';
	html += '<thead><tr>';
	html += '<th style="font-size: 11px !important; padding: 6px 2px !important; white-space: nowrap !important; text-align: center;">구분</th>';
	html += '<th style="font-size: 11px !important; padding: 6px 2px !important; white-space: nowrap !important; text-align: center;">소속</th>';
	html += '<th style="font-size: 11px !important; padding: 6px 2px !important; white-space: nowrap !important; text-align: center;">성명</th>';
	html += '<th style="font-size: 11px !important; padding: 6px 2px !important; white-space: nowrap !important; text-align: center;">' + window.pm51EscapeHtml(periodHeader) + '</th>';
	html += '</tr></thead><tbody>';

	travelerList.forEach(function(row) {
		row = row || {};
		var isOutSrc = window.pm51IsOutSrcTraveler(row);
		var badgeHtml = isOutSrc
			? '<span style="color:#d9534f; font-weight:bold;">외주</span>'
			: '<span style="color:#337ab7; font-weight:bold;">직원</span>';
		var deptNm = $.trim(row.deptNm || '');
		if (isOutSrc && deptNm === '외주') deptNm = '';
		var userNm = $.trim(row.userNm || row.userId || '');
		var posNm = $.trim(row.positionNm || '');
		var nameWithPos = userNm + (posNm ? ' ' + posNm : '');

		var stDt = fmtDate(row.tripStDtm || fallbackSt);
		var edDt = fmtDate(row.tripEdDtm || fallbackEd);
		var periodStr = (stDt && edDt) ? (stDt + sep + edDt) : (stDt || edDt || '-');

		html += '<tr>';
		html += '<td style="text-align: center; font-size: 11px; padding: 5px 2px;">' + badgeHtml + '</td>';
		html += '<td style="text-align: center; font-size: 11px; padding: 5px 3px;">' + (deptNm ? window.pm51EscapeHtml(deptNm) : '-') + '</td>';
		html += '<td style="text-align: center; font-size: 11px; padding: 5px 3px; font-weight: bold;">' + (nameWithPos ? window.pm51EscapeHtml(nameWithPos) : '-') + '</td>';
		html += '<td style="text-align: center; font-size: 10px; line-height: 1.2; padding: 5px 2px;">' + window.pm51EscapeHtml(periodStr) + '</td>';
		html += '</tr>';
	});

	html += '</tbody></table>';
	return html;
};
