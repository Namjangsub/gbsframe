
// PM51 순차결재 대상 결재구분. 값이 있으면 "선행되어야 하는 신청부서 결재구분"을 의미한다.
// (관리부서 결재는 신청부서 결재가 모두 완료되어야 진행 가능 - 서버 validatePm51SequentialApproval과 동일 기준)
var PM51_SEQ_GENERAL_OF = {
	'TODODIV2190': '', 'TODODIV2200': '', 'TODODIV2300': '',		// 신청부서(출장신청서/출장복명서/휴가신청서)
	'TODODIV2191': 'TODODIV2190', 'TODODIV2201': 'TODODIV2200'	// 관리부서(출장신청서/출장복명서)
};

// PM51(출장신청서 TODODIV2190/2191, 출장복명서 TODODIV2200/2201) 순차결재 진입 안내.
// 본인 차례가 아니면 blocked=true(결재버튼 차단)와 함께 순차 순서상 가장 앞선 미결자를 지목한다.
// 관리부서(2191/2201) 결재자는 신청부서(2190/2200) 결재가 먼저 완료되어야 하므로 신청부서 미결자를 우선 안내한다.
// 대상 문서가 아니거나 본인 차례이면 빈 결과를 반환하므로 타 모듈에는 영향이 없다.
function pm51SequentialNotice(list, colSpan) {
	var result = { blocked: false, message: '', html: '' };
	if (!list || list.length === 0) return result;

	var myRow = null;
	$.each(list, function(idx, row) {
		if (row.todoId == jwt.userId) { myRow = row; return false; }
	});
	if (!myRow || !PM51_SEQ_GENERAL_OF.hasOwnProperty(myRow.todoDiv2CodeId)) return result;
	if (myRow.sanctnSttus == 'Y') return result;	//본인 승인 완료 건(결재의견 수정)은 제한하지 않는다.

	var generalDiv = PM51_SEQ_GENERAL_OF[myRow.todoDiv2CodeId];	//관리부서 결재구분이면 선행 신청부서 결재구분
	var isMngApprover = !!generalDiv;

	//순차 순서(신청부서 -> 관리부서)대로 본인 차례 앞의 미결자를 모두 모은다.
	var pendingList = [];
	if (isMngApprover && myRow.todoNo) {
		$.each(pm51PendingRowsAsc(pm51FetchApprovalLine(myRow.todoNo, generalDiv), 0), function(idx, row) {
			pendingList.push({ lineNm: '신청부서', row: row });
		});
	}
	// 결재함 진입 파라미터(todoKey/sanctnSn)에 따라 list에 본인 행 1건만 담겨 오는 경우가 있으므로,
	// 같은 결재선의 앞 순번 판정은 문서번호+결재구분으로 전체를 다시 조회해서 수행한다.
	var ownRows = pm51FetchApprovalLine(myRow.todoNo, myRow.todoDiv2CodeId);
	if (ownRows.length === 0) ownRows = list;
	var mySn = Number(myRow.sanctnSn || 0);
	$.each(pm51PendingRowsAsc(ownRows, mySn), function(idx, row) {
		var sn = Number(row.sanctnSn || 0);
		// 관리부서(1번 최정민, 2번 이영만)는 병행 결재가 가능하므로,
		// 2번 결재자(이영만)에게는 1번(최정민) 미결을 차단 사유로 잡지 않는다.
		if (isMngApprover && mySn === 2 && sn === 1) {
			return true;
		}
		// 같은 병렬 단계(헤드 + 연속 AGREE) 멤버는 상호 차단하지 않는다.
		if (isWb20SameParallelStep(ownRows, mySn, sn)) {
			return true;
		}
		pendingList.push({ lineNm: isMngApprover ? '관리부서' : '신청부서', row: row });
	});
	if (pendingList.length === 0) return result;

	//순차상 가장 앞선 미결자를 지목하고, 미결자가 여러 명이면 순서대로 함께 안내한다.
	var firstItem = pendingList[0];
	var firstNm = pm51NameWithJik(firstItem.row);
	var firstDesc = (isMngApprover && firstItem.lineNm === '신청부서') ? '신청부서 결재자' : '이전결재자';
	var particle = pm51SubjectParticle(firstNm);

	result.blocked = true;
	// 본인이 바로 다음 차례(앞의 미결자가 1명)이면 해당 결재자를 지목해서 알리고,
	// 부사장처럼 앞에 여러 명이 남아 있으면 특정인을 지목하지 않고 진행 불가 사유만 알린다.
	// 미결자 전체 목록은 결재선 아래 안내문구(html)에 계속 표시된다.
	var closingMsg = '이전 결재가 완료되어야 결재를 진행할 수 있습니다.';
	result.message = (pendingList.length === 1)
		? (firstDesc + ' ' + firstNm + particle + ' 승인하지 않은 상태입니다.\r\n' + closingMsg)
		: closingMsg;

	var htmlList = '';
	if (pendingList.length > 1) {
		$.each(pendingList, function(idx, item) {
			htmlList += '<br>' + (idx + 1) + '. ' + item.lineNm + ' ' + item.row.sanctnSn + '순번 ' + pm51NameWithJik(item.row);
		});
		htmlList = '<br><b>[미결 결재자]</b>' + htmlList;
	}
	result.html = '<tr><td colspan="' + colSpan + '" style="text-align:left; padding:8px; color:#d9534f; background:#fff8f8; border-top:1px solid #dbdbdb;">'
		+ firstDesc + ' <b>' + firstNm + '</b>(순번 ' + firstItem.row.sanctnSn + ')' + particle + ' 승인하지 않은 상태입니다.<br>'
		+ '이전 결재가 완료되어야 결재를 진행할 수 있습니다.'
		+ htmlList
		+ '</td></tr>';
	return result;
}

// 지정한 문서번호/결재구분의 결재선 전체를 조회한다. (결재함 진입 파라미터에 따라 화면에 넘어온 목록이
// 본인 행만 담고 있을 수 있으므로, 순차 판정은 항상 이 조회 결과를 기준으로 한다.)
function pm51FetchApprovalLine(todoNo, todoDiv2CodeId) {
	if (!todoNo || !todoDiv2CodeId) return [];
	var rows = [];
	postAjaxSync("/user/wb/wb20/selectGetApprovalList", { todoNo: todoNo, todoDiv2CodeId: todoDiv2CodeId }, null, function(data) {
		rows = data.resultList || [];
	});
	return rows;
}

// 동일 병렬 결재 단계(헤드 APPR/AGREE + 연속 AGREE, 중간 COOP/REF 건너뜀) 판정 - 서버 ApprovalLineRules.isSameStep과 동일
function isWb20SameParallelStep(rows, snA, snB) {
	if (!rows || !rows.length || !snA || !snB) return false;
	var sorted = rows.slice().sort(function(a, b) { return Number(a.sanctnSn || 0) - Number(b.sanctnSn || 0); });
	var bindingStep = -1, lastBinding = null, stepA = -1, stepB = -2;
	for (var i = 0; i < sorted.length; i++) {
		var t = $.trim(sorted[i].lineType || '') || 'APPR';
		if (t === 'REFERENCE') t = 'REF';
		var sn = Number(sorted[i].sanctnSn || 0);
		if (t === 'COOP' || t === 'REF') {
			var skipId = -1 - i;
			if (stepA < 0 && sn === snA) stepA = skipId;
			if (stepB < 0 && sn === snB) stepB = skipId;
			continue;
		}
		var isBindPrev = (lastBinding === 'APPR' || lastBinding === 'AGREE');
		if (!(t === 'AGREE' && lastBinding !== null && isBindPrev)) {
			bindingStep++;
		}
		if (stepA < 0 && sn === snA) stepA = bindingStep;
		if (stepB < 0 && sn === snB) stepB = bindingStep;
		lastBinding = t;
	}
	return stepA >= 0 && stepA === stepB;
}

// 미결(sanctnSttus!=='Y') 구속 결재행을 순번 오름차순으로 반환. maxSn을 주면 그 순번보다 앞선 행만 대상으로 한다.
// 비구속 라인(COOP/POST/REF/REFERENCE)은 선행 차단에 포함하지 않는다.
function pm51PendingRowsAsc(rows, maxSn) {
	var pending = [];
	$.each(rows || [], function(idx, row) {
		if (row.sanctnSttus == 'Y') return;
		var lt = $.trim(row.lineType || '') || 'APPR';
		if (lt === 'COOP' || lt === 'POST' || lt === 'REF' || lt === 'REFERENCE') return;
		var sn = Number(row.sanctnSn || 0);
		if (!sn) return;
		if (maxSn && sn >= maxSn) return;
		pending.push(row);
	});
	pending.sort(function(a, b) { return Number(a.sanctnSn || 0) - Number(b.sanctnSn || 0); });
	return pending;
}

// 결재자 표기: 이름 뒤에 직급을 붙인다. (예: 홍길동팀장) 직급이 없으면 이름만 사용한다.
function pm51NameWithJik(row) {
	var nm = $.trim((row && (row.todoNm || row.todoId)) || '');
	var jik = String((row && row.jik) || '').replace(/\s/g, '');	//직급 가운데 공백까지 제거
	return jik ? (nm + jik) : nm;
}

// 주격조사 선택: 마지막 글자에 받침이 있으면 '이', 없으면 '가'. (예: 홍길동팀장이 / 김영희대리가)
function pm51SubjectParticle(text) {
	var last = (text || '').slice(-1);
	var code = last.charCodeAt(0);
	if (code >= 0xAC00 && code <= 0xD7A3) {
		return ((code - 0xAC00) % 28) > 0 ? '이' : '가';
	}
	return '이';
}

//결재승인 버튼
///commApprovalMobile.js 모듈에서 일괄 처리하게 변경
//function approvalConfirm() {
//	commApprovalMobile.confirmApproval();
//}
// history.back()은 실패 여부를 반환하지 않으므로, 현재 화면에 남아 있으면 결재목록으로 이동한다.
function backAfterMobileApproval() {
	var listUrl = '/static/mobile/admin/cm/cm11/M08.html';
	if (window.history.length <= 1) {
		window.location.replace(listUrl);
		return;
	}
	var currentUrl = window.location.href;
	var timer = setTimeout(function () {
		window.removeEventListener('pagehide', cancelFallback);
		if (window.location.href === currentUrl) window.location.replace(listUrl);
	}, 1000);
	function cancelFallback() {
		clearTimeout(timer);
		window.removeEventListener('pagehide', cancelFallback);
	}
	window.addEventListener('pagehide', cancelFallback);
	try {
		window.history.back();
	} catch (e) {
		cancelFallback();
		window.location.replace(listUrl);
	}
}

function approvalConfirm() {
	$('#appConfirmAnchor').hide();
	if (commApproval.confirmApproval()) {
		backAfterMobileApproval();
		return true;
	}
	$('#appConfirmAnchor').show();
}

//보완요청 버튼
function approvalMemoComment() {
	$('#appConfirmAnchor').hide();
	if (commApproval.approvalMemoComment()) {
		window.history.back();
		return true;
	}
	$('#appConfirmAnchor').show();
}

//결재 메인
function Approval(htmlParam, param, popParam) {
	this.htmlParam = htmlParam;		//결재창 출력영역
	this.param = param;				//ADD 한 param
	this.popParam = popParam;		//부모창에서 공통팝업으로 전달한 param
	Object.assign(this.param, this.popParam);
	//this.boldFont = "font-weight:bold; color:blue;";
	this.boldFont = "<font style='font-weight:bold; color:blue;'>";

	this.todoId = null;
	this.applyBtn = false;
	var approvalParam = {}

	//html make
	this.makeHtml = function() {

		var trTempl = this.htmlTr();
		var boldFont = this.boldFont;
		var todoId = this.todoId;
		var applyBtn = this.applyBtn;
		//sanctnSn reset
		if( $("#appLine tr").length > 0 ) {
			delete this.param.sanctnSn;
			delete this.param.todoKey;
		}

		let actionType = (this.param.todoDiv1CodeNm == '결재') ? '결재승인' : '공유확인';

		if( !htmlParam.htmlArea ) {
			alert( '결재란 영역을 찾을수 없습니다. \r\nex) <div id="approval_area"></div>');
			return false;
		}

			$('#main_area').css('padding', '0px');
//			console.log('---html make');
			var htmlId = htmlParam.htmlArea;
			var htmlTable = `
			<div class="" style="display: block; width: 100%; height: 100%; margin-bottom: 30px; border:0px solid #eee; padding-bottom:5px;">
				<!--
		        <h3 class="location">
		          <span class="page_tit" style="text-align: left;">결재</span>
		        </h3>
		        -->
				<!--결재 테이블 -->
		        <div clss="contents" id="applist" style="whdth:100%; height: 100%; padding: 0px">
			    	<!-- 결재라인 table -->
			    	<table id="appLine" class="table_input">
			    		<colgroup>
			    			<col width="9%">
			    			<col width="14%">
							<col width="11%">
							<col width="11%">
			    			<col width="23%">
			    			<col width="12%">
			    			<col width="20%">
			    		</colgroup>
			    		<tr id="appH">
			    			<th class="appTh">순번</th>
			    			<th class="appTh">결재자</th>
							<!-- <th class="appTh">투입공수</th> -->
							<th class="appTh">투입시간</th>
							<th class="appTh">소요일수</th>
			    			<th class="appTh">결재의견</th>
			    			<th class="appTh">상태</th>
			    			<th class="appTh">결재일자</th>
			    		</tr>
			    	</table>
			    	<div class="mobile_mid_btn" style="text-align: center; float:center; padding-top:10px;" id="appBtnDiv">
					<button	type="button" style="height: 40px;  width: 90px;" id="appConfirmAnchor" onclick="approvalConfirm();" >${actionType}</button>
					<button type="button" style="height: 40px;  width: 90px;" id="appConfirmAnchor"  onclick="approvalMemoComment();">보완요청</button>
					<button type="button" class="close_btn" style="height: 40px;  width: 90px;" id="appConfirmAnchor" onclick="window.history.back();" >닫기</button>
					</div>
		        </div>
				<!--결재 테이블 end-->
		    </div>
			`;

			$("#"+htmlId).html('');
			$("#"+htmlId).append(htmlTable);
			//결재일경우에만 결재진행상태 표시함

			if (this.param.todoDiv1CodeNm == '공유') {
				$('#appLine').remove();
				applyBtn = true;
			} else {  //결재인경우
				//팀장 이슈 조치결과 결재일경우 위험성 평가 기능 추가 하기위함   남장섭 240618
				var actDngEval = `
							<tr style="text-align: right;">
				                <th class="hit" colspan=2>위험도 평가</th>
				                <td colspan=1>
				                    <select id="actDngEvalTodo" name="actDngEvalTodo"msg="위험도 평가" required>
				                        <option value="">선택</option>
										<option value="ACTDNG01">상</option>
										<option value="ACTDNG02">중</option>
										<option value="ACTDNG03">하</option>
									</select>
				                </td>
								<td colspan=2></td>
				            </tr>
							`;
				var confrmActDngEval = '';
				//결재라인 read
				var sameTimeResultChk = this.param.sameTimeResultChk;	// 발주요청서 결재시 해당 건 동시등록여부 체크
				var viewOnlyMode = this.param.viewOnly === 'Y';	// 완료/반려 건 조회 모드: 결재 행 readonly 유지, 결재 버튼 미노출
				postAjaxSync("/user/wb/wb20/selectGetApprovalList", this.param, null
					, function(data){
						var list = data.resultList;
						// 자료 생성순서(결재 순번) 오름차순 정렬 → 위에서 아래로 순차 배열 (표시 순서만 변경, 조회 SQL은 백엔드 로직 공유로 미변경)
						if (list && typeof list.sort === "function") {
							list.sort(function(a, b) { return (Number(a.sanctnSn) || 0) - (Number(b.sanctnSn) || 0); });
						}
						var todoCfOpnHid = "";
		 				if( data.resultList.length > 0 ) {

		 					var htmlTr = "";
			 				$("#appLine tr").eq(0).next().remove();
					        $.each(list, function (idx, data) {
			 					var html = trTempl;
								html = html.replace(/@@deptId@@/g, data.todoId); // 각 행의 부서 코드
								html = html.replace(/@@todoKey@@/g, data.todoKey);
								//html = html.replace(/@@item1@@/gi, (idx+1));		//순번
								html = html.replace(/@@item1@@/gi, data.sanctnSn);		//순번
								html = html.replace(/@@item2@@/gi, data.todoNm);		//결재자명
								html = html.replace(/@@chatBtn@@/gi, typeof buildTeamsChatBtnHtml === 'function' ? buildTeamsChatBtnHtml(data.todoId, data.todoNm) : '');
								var todoCfOpn = data.todoCfOpn;
								if( typeof(todoCfOpn)== "undefined" || todoCfOpn=="" ) todoCfOpn = "";
								html = html.replace(/@@item4@@/gi, todoCfOpn);		//결재의견
								//본인해당시 볼드처리 - button 활성화
								if( data.todoId != "undefined" && (data.todoId == jwt.userId ) ) {
									html = html.replace(/@@bold@@/gi, boldFont);
									todoId = data.todoId;
									//applyBtn SHOW - 순번이 1이거나 이전 결재 상태가 Y일 경우
									if( data.sanctnSttus != "undefined" && data.sanctnSttus == "N"  ) {
										// 관리부서(TODODIV2191/2201) 결재선에서 1번(최정민)과 2번(이영만)은 병행 결재이므로
										// 2번 결재자(이영만)도 1번 승인 여부와 관계없이 바로 결재할 수 있다.
										var isMngLine1or2 = (data.todoDiv2CodeId === "TODODIV2191" || data.todoDiv2CodeId === "TODODIV2201") && (data.sanctnSn == "1" || data.sanctnSn == "2");
										if( data.sanctnSn == "1" || data.preSttus=="Y" || typeof(data.preSttus)=="undefined" || isMngLine1or2) {
											applyBtn = true;
										}
									//결재가 1건일 경우
									} else if( data.sanctnSn == "1" && typeof(data.preSttus)=="undefined" ) {
										applyBtn = true;
									}
									//PM51(출장신청서 TODODIV2190/2191, 출장복명서 TODODIV2200/2201) 및 PM08(휴일대체근무 TODODIV2410/2420)은 순차결재 문서이므로
									//차례가 아닌 결재자에게는 결재버튼을 노출하지 않는다(서버 validatePm51SequentialApproval과 동일 기준).
									//단, 본인이 이미 승인한 건은 결재의견 수정을 위해 버튼을 유지한다.
									var pm51SeqDivs = ["TODODIV2190", "TODODIV2191", "TODODIV2200", "TODODIV2201", "TODODIV2300", "TODODIV2410", "TODODIV2420"];
									var isPm51Seq = ($.inArray(data.todoDiv2CodeId, pm51SeqDivs) > -1);
									if (isPm51Seq) {
										if (data.sanctnSttus == "Y") applyBtn = true;	//의견수정
									} else {
										//결재문서가 수주목표가 결재가 아니면 순서 상관없이 결재처리 가능함. 20240625 남장섭
										if (data.todoDiv2CodeId != "TODODIV2100") {
											applyBtn = true;
										}
										//다음순번이 미결재일 경우 결재의견 가능하게 변경
										if( data.nextSttus=="N") applyBtn = true;
									}
									//만족시 버튼 show
									if( applyBtn == true && !viewOnlyMode ) {
										approvalParam.todoKey = data.todoKey;
										approvalParam.sanctnSn = data.sanctnSn;
										approvalParam.coCd = data.coCd;
										approvalParam.todoDiv1CodeId = data.todoDiv1CodeId;
										approvalParam.todoDiv2CodeId = data.todoDiv2CodeId;
										approvalParam.todoNo = data.todoNo;
										html = html.replace(/readonly/gi, "");		//결재의견 input
										// PM08 휴일대체근무 신청/결과(TODODIV2410/2420) 결재자가 담당팀장 본인이면
										// 확인의견(담당팀장 의견) 입력을 필수로 만든다 - confirmApproval에서 이 마커를 검사한다.
										if ((data.todoDiv2CodeId === 'TODODIV2410' || data.todoDiv2CodeId === 'TODODIV2420') && data.deptTeamManager === 'TEAM01') {
											html = html.replace('</textarea>', '</textarea><input type="hidden" name="requiredOpn" value="YES">');
										}
										//팀장 이슈 조치결과 결재일경우 위험성 평가 기능 추가 하기위함   남장섭 240618
						 				// if( data.todoDiv2CodeId=='TODODIV2090' && data.teamManager == 'TEAM01' ) {
						 				// 	confrmActDngEval = actDngEval;
						 				// }
									}
								}
								if(applyBtn == false) {
									html = html.replace(/@@bold@@/gi, "");
								} else {
									html = html.replace(/@@bold@@/gi, "");
								}
								// ==============================================================================================
								// 1. 문제, 발주요청서(결과따로/결과일괄) 결재시 팀장 공수입력 처리
								// 2. 문제(결과)에 대한 결재(TODODIV2090)
								// 3. 발주요청서 결과 따로 등록 건은 TODODIV2030 이렇게 들어오기 때문에 결과팝업창에서 처리가능
								// 4. 발주요청서결과 일괄등록 건은 TODODIV2020 이 구분자만 존재하므로 this.param.sameTimeResultChk 에서 동시 여부 판단
								// 5. this.param.sameTimeResultChk == 'Y' 이면 동시 등록
								// 6. this.param.sameTimeResultChk == 'N' 이면 따로 등록
								let editable = false; // 투입공수 입력여부 플래그
								// 본인결재건이면서 팀장일때
								if (applyBtn && (data.deptTeamManager === 'TEAM01' || data.teamManager === '평가' || data.teamManager === 'Y') && jwt.userId === data.todoId && ['GUN30', 'GUN40', 'TRN50', 'GUN60', 'GUN70'].includes(jwt.deptId.slice(0, 5))) {
									if  ((data.todoDiv2CodeId === 'TODODIV2020' && (sameTimeResultChk === 'Y' || data.sameTimeResult == 'Y') && !['COBTP00','COBTP01','COBTP04','COBTP06','COBTP08','COBTP09'].includes(data.partCd))
											|| (data.todoDiv2CodeId === 'TODODIV2090')
											|| (data.todoDiv2CodeId === 'TODODIV2030' && !['COBTP00','COBTP01','COBTP04','COBTP06','COBTP08','COBTP09'].includes(data.partCd))){
											editable = true;
									}
								}
								// 투입시간·소요일수 입력가능
								if (editable) {
									html = html.replace(
										/@@item3Hr@@/gi,
										`<input type="text" name="actHr" class="form-control" inputmode="decimal" value="${(data.actHr !== undefined && data.actHr !== null) ? data.actHr : ''}" style='text-align:center; padding-right:5px; height:40px;' onfocus="if(!this.readOnly && this.value==='0') this.value='';" oninput="this.value = this.value.replace(/[^0-9.]/g, '').replace(/(\\..*)\\./g, '$1').replace(/^0+(?=\\d)/, '');" required msg="투입시간">
										 <input type="hidden" name="actTeamManager" value="${data.deptTeamManager}">
										 <input type="hidden" name="requiredMh" value="YES">`
									);
									html = html.replace(
										/@@item3Day@@/gi,
										`<input type="text" name="actDay" class="form-control" inputmode="numeric" value="${(data.actDay !== undefined && data.actDay !== null) ? data.actDay : ''}" style='text-align:center; padding-right:5px; height:40px;' onfocus="if(!this.readOnly && this.value==='0') this.value='';" oninput="this.value = this.value.replace(/[^0-9]/g, '').replace(/^0+(?=\\d)/, '');" required msg="소요일수">`
									);
								} else {
									// 읽기전용
									html = html.replace(
										/@@item3Hr@@/gi,
										`<input type="text" name="actHr" readonly value="${(data.actHr !== undefined && data.actHr !== null) ? data.actHr : ''}" style='text-align:center; padding-right:5px; height:40px;'>`
									);
									html = html.replace(
										/@@item3Day@@/gi,
										`<input type="text" name="actDay" readonly value="${(data.actDay !== undefined && data.actDay !== null) ? data.actDay : ''}" style='text-align:center; padding-right:5px; height:40px;'>`
									);
								}

								// ==============================================================================================

								//console.log('--applyBtn--' + applyBtn);
								html = html.replace(/@@item5@@/gi, data.sanctnSttusNm);		//상태명
								html = html.replace(/@@item6@@/gi, data.todoCfDt);		//확인(결재)일자
								htmlTr += html;
							});
						}
						$("#appLine").append(htmlTr);

						// 확인의견(담당팀장 의견 등) textarea 높이를 내용 길이에 맞춰 자동 조절한다.
						// (readonly 해제된 본인 행은 입력 중에도 실시간으로 늘어나도록 input 이벤트도 바인딩)
						$("#appLine textarea[name='todoCfOpn']").each(function() {
							this.style.height = 'auto';
							this.style.height = Math.max(this.scrollHeight, 40) + 'px';
						});
						$("#appLine").off('input.autoresizeOpn').on('input.autoresizeOpn', 'textarea[name="todoCfOpn"]', function() {
							this.style.height = 'auto';
							this.style.height = Math.max(this.scrollHeight, 40) + 'px';
						});

						//팀장 이슈 조치결과 결재일경우 위험성 평가 기능 추가 하기위함   남장섭 240618
						$("#appLine").append(confrmActDngEval);

						//PM51 순차결재: 본인 차례가 아니면 결재버튼을 차단하고, 진입 시 어느 결재자에서 멈춰 있는지 알린다.
						var pm51Notice = pm51SequentialNotice(list, 6);
						if (pm51Notice.blocked) {
							applyBtn = false;
							$("#appLine").append(pm51Notice.html);
							if (pm51Notice.message) customAlert(pm51Notice.message);
						}

				});		//end ajax
			}
			this.todoId = todoId;
			this.applyBtn = applyBtn && this.param.viewOnly !== 'Y';
			//btn control
			this.applyBtnCtrl();
			if( this.applyBtn ) {
				Object.assign(this.param, approvalParam);
			}
	}

	//btn show & auth
	this.applyBtnCtrl = function() {
		if( this.applyBtn ) {
			$("#appBtnDiv").show();
			$("#appConfirmAnchor").attr("onclick", "approvalConfirm()");

			const $tr = $("#appLine tr").find("font").closest("tr");
			//본인 결재의견
			const todoCfOpn = ($tr.find('textarea[name="todoCfOpn"]').val() ?? '').trim();
			// 2) 상태값: textarea가 들어있는 td의 "바로 다음 td"
			const status = $tr.find('textarea[name="todoCfOpn"]').closest('td').next('td').text().trim();   // "미승인" 또는 "승인"

			if(status === '승인') {
				$("#appConfirmAnchor").text("의견수정");
			}
		} else {
			//hide
			$("#appBtnDiv").hide();
			$("#appConfirmAnchor").removeAttr("onclick");
		}
		return;
	}

	//loop contents html
	this.htmlTr = function() {
		var html = `
    		<tr data-dept-id="@@deptId@@" data-todoKey="@@todoKey@@" style="border-bottom:1px solid #dbdbdb;">
    			<td class="appTd">@@item1@@</td>
    			<td class="appTd">@@bold@@@@item2@@</font>@@chatBtn@@</td>
				<!-- <td class="appTd">@@item3@@</td> -->
				<td class="appTd">@@item3Hr@@</td>
				<td class="appTd">@@item3Day@@</td>
    			<td class="appTd" ><textarea class='form-control' rows='2'  name='todoCfOpn' readonly="readonly">@@item4@@</textarea></td>
    			<td class="appTd">@@item5@@</td>
    			<td class="appTd">@@item6@@</td>
    		</tr>
			`;
		return html;
	}

	//승인 ajax
	this.confirmApproval = function(param) {

		const isQm2020SameTime = (this.param.todoDiv2CodeId === "TODODIV2020" && (this.param.sameTimeResultChk === 'Y' || $('#popFormQ01 #sameTimeResult').val() === 'Y'));
		if (this.applyBtn && (isQm2020SameTime || (this.param.todoDiv2CodeId === "TODODIV2030") || (this.param.todoDiv2CodeId === "TODODIV2090")) && this.param.teamManager == '평가' ) {
			if (isQm2020SameTime || (this.param.todoDiv2CodeId === "TODODIV2030")) {
				if (!['COBTP00', 'COBTP01', 'COBTP04', 'COBTP06', 'COBTP08', 'COBTP09'].includes($("#partCd").val())) {
					if (!inputValidation($('.popup_area [required]'))) {
						return false;
					}
					if (!$("input[name='FDMTSOLUT']:checked").val() && this.param.teamManager == '평가') {
						customAlert("근본원인을 선택해주세요.");
						return false;
					}
				}
			} else {
				if (!inputValidation($('.popup_area [required]'))) {
					return false;
				}
				if (!$("input[name='FDMTSOLUT']:checked").val()) {
					customAlert("근본원인을 선택해주세요.");
					return false;
				}
			}
		}

		// 평가대상인지 확인하고 평가대상은 결재방지
		let chkFlag = true;

		if (this.applyBtn && this.param.teamManager == '평가') {
			const isNormalOrderPart = ['COBTP00', 'COBTP01', 'COBTP04', 'COBTP06', 'COBTP08', 'COBTP09'].includes($("#partCd").val());
			if (isQm2020SameTime || this.param.todoDiv2CodeId === "TODODIV2030") {
				if (this.param.todoDiv2CodeId === "TODODIV2020" && typeof ModalApp !== 'undefined' && typeof ModalApp.updateQualityResultComment === 'function') {
					chkFlag = ModalApp.updateQualityResultComment('결과수정');
				} else if (typeof updateQualityResultComment === 'function') {
					chkFlag = updateQualityResultComment('결과수정');
				} else if (isNormalOrderPart) {
					chkFlag = true;
				} else {
					customAlert("상세화면에서 근본원인 및 예방대책을 입력한 후 결재해 주세요.");
					chkFlag = false;
				}
			} else if (this.param.todoDiv2CodeId === "TODODIV2090") {
				if (typeof updateIssueComment === 'function') {
					chkFlag = updateIssueComment('결과수정');
				} else {
					customAlert("상세화면에서 근본원인 및 예방대책을 입력한 후 결재해 주세요.");
					chkFlag = false;
				}
			}

			if (!chkFlag) {
				return false;
			}
		}

		//승인 save
		if( !this.applyBtn ) {
			  return false
		}
			if( this.param.todoDiv1CodeNm == "공유" ) {
				if( this.param.sanctnSttus == "N" ) {
					if( confirm("확인 처리 하시겠습니까?") ) {
					    if (this.param.todoKey != undefined) {
						 	 var today = new Date();
						     var strDate = today.getFullYear()+"-"+('0'+(today.getMonth()+1)).slice(-2)+"-"+('0'+today.getDate()).slice(-2);

						     var formData = new FormData();
						     formData.append("todoKey", this.param.todoKey);
						     formData.append("creatId", jwt.userId);
						     formData.append("creatPgm", this.param.pgmId);
						     //formData.append("todoCfDt", strDate);
						     filePutAjax("/user/wb/wb20/toDoCfDtUpdate", formData, function(data){
						         if(data.resultCode == 200){
									this.applyBtn = false;
						         }
						     });
					    }
					}
				}
				return true;
			} else if( this.param.todoDiv1CodeNm == "결재" ) {

				// dept-id 기준으로 대상 tr 선택
				var $tr = $('tr[data-dept-id="'+ jwt.userId+'"]');

				// 각 항목 추출
				// var actMh = gPasFloatChk($tr.find('input[name="actMh"]').val());
				var actHrRaw = ($tr.find('input[name="actHr"]').val() || '').replace(/,/g, '').trim();
				var actDayRaw = ($tr.find('input[name="actDay"]').val() || '').replace(/,/g, '').trim();
				var requiredMh = $tr.find('input[name="requiredMh"]').val();
				var actTeamManager = $tr.find('input[name="actTeamManager"]').val();
				// var todoCfOpn = $tr.find('textarea[name="todoCfOpn"]').val();
				var todoCfOpn = ($tr.find('textarea[name="todoCfOpn"]').val() ?? '').trim();
				var requiredOpn = $tr.find('input[name="requiredOpn"]').val();

				// PM08 휴일대체근무 신청/결과 결재자가 담당팀장 본인이면 확인의견 입력 필수
				// (todoCfOpn은 아래에서 그대로 insertApprovalLine paramMap에 담겨 결재승인과 함께 저장된다)
				if (requiredOpn == 'YES' && todoCfOpn == '') {
					customAlert('담당팀장 의견을 입력해주세요.');
					return false;
				}

				//부서코드 영업, 기술연구소, 구매, 생산팀의 팀장이면 결과 등록시 해당팀의 투입시간·소요일수 입력 필수임
				// $('#requiredMh').val() == 'YES'   담당팀 투입시간·소요일수 필수입력 대상임
				if (requiredMh == 'YES') {
					if (actHrRaw === '' || isNaN(Number(actHrRaw)) || Number(actHrRaw) < 0) {
						customAlert('투입시간을 0 이상의 숫자로 입력해주세요.');
						return false;
					}
					if (Number(actHrRaw) > 1200) {
						customAlert('투입시간은 1200 이하로 입력해주세요.');
						return false;
					}
					if (actDayRaw === '' || !/^[0-9]+$/.test(actDayRaw)) {
						customAlert('소요일수를 0 이상의 정수로 입력해주세요.');
						return false;
					}
					if (parseInt(actDayRaw, 10) > 150) {
						customAlert('소요일수는 150 이하로 입력해주세요.');
						return false;
					}
				}

				if (!inputValidation($('.popup_area [required]'))) {
					return false;
				}
				var confirmYn = false;
				//본인 결재의견
				todoCfOpn = ($("#appLine tr").find("font").closest("tr").find("textarea[name=todoCfOpn]").val() ?? todoCfOpn ?? '').trim();
				//입력값 set
				var paramMap = {
						"todoId" 			: jwt.userId
						, "todoCfOpn" 		: todoCfOpn
						, "issNo" 			: $('#issNo').val() || this.param.issNo || this.param.todoNo || $('#todoNo').val()
						// , "actMh"			: actMh
						// , "etcField1"		: actMh			//팀장 작업공수 입력용으로 활용 2025.07.22
						, "actHr"			: actHrRaw
						, "actDay"			: actDayRaw
						, "actTeamManager"	:  actTeamManager
						, "reqNo" 			: $('#reqNo').val() || this.param.reqNo || this.param.todoNo || $('#todoNo').val()
						, "actDngEval"		: $('#actDngEvalTodo').val()
						, "deptId"			: jwt.deptId.slice(0,5)
						, "sameTimeResultChk" : this.param.sameTimeResultChk || ''
				}

				Object.assign(paramMap, this.param);
				paramMap.issNo = paramMap.issNo || paramMap.todoNo || $('#todoNo').val();
				paramMap.reqNo = paramMap.reqNo || paramMap.todoNo || $('#todoNo').val();
				postAjaxSync("/user/wb/wb20/insertApprovalLine", paramMap, null, function(data){
					if(data.resultCode == 200){
						confirmYn = true;
						let todoYn = (data.result && data.result.todoYn) ? data.result.todoYn : '';
						let notifyHandledByAm = (data.result && data.result.notifyHandledByAm) ? data.result.notifyHandledByAm : '';
						// PM51/PM07/PM08/... 공용: 순차결재 대상 판정
						var isPm51Seq = paramMap.todoDiv2CodeId === 'TODODIV2190' || paramMap.todoDiv2CodeId === 'TODODIV2191'
						             || paramMap.todoDiv2CodeId === 'TODODIV2200' || paramMap.todoDiv2CodeId === 'TODODIV2201'
						             || paramMap.todoDiv2CodeId === 'TODODIV2300'
						             || paramMap.todoDiv2CodeId === 'TODODIV2410' || paramMap.todoDiv2CodeId === 'TODODIV2420';
						if( todoYn == "Y" || todoCfOpn != '') {		//모든 결재요청이 완료되면 카톡 전송
							paramMap.bigo = "";		//보완요청일경우만 자료가 있음.

							if (notifyHandledByAm !== 'Y') {
								sendTodoFinal(paramMap);
							}
						} else if (notifyHandledByAm !== 'Y' && isPm51Seq) {
							// PM51/PM07/PM08/... 순차결재: 중간 결재자가 결재의견 없이 승인하면 sendTodoFinal()이 호출되지 않아
							// 다음 차례 결재자에게 결재요청 알림톡이 발송되지 않던 문제 보완.
							var pm51HasNext = notifyPm51NextApprover(paramMap.todoNo, paramMap.todoDiv2CodeId, paramMap.pgmId);
							if (!pm51HasNext && typeof PM51_SEQUENTIAL_DIV_MAP !== 'undefined' && PM51_SEQUENTIAL_DIV_MAP.hasOwnProperty(paramMap.todoDiv2CodeId)) {
								// 신청부서(개인) 결재가 모두 완료됨 -> 관리부서 결재 1번 순번에게 시작 알림
								notifyPm51NextApprover(paramMap.todoNo, PM51_SEQUENTIAL_DIV_MAP[paramMap.todoDiv2CodeId], paramMap.pgmId);
							}
						}

					} else {
						customAlert(data.resultMessage || "승인중 오류가 발생 되었습니다.");
					}
				});
				if( confirmYn ) {
					this.makeHtml();
					this.applyBtn = false;
					this.applyBtnCtrl();
				}
				return confirmYn;
			} //결재 END
	}

	//보완요청 ajax
	this.approvalMemoComment = function(param) {
		// dept-id 기준으로 대상 tr 선택
		var $tr = $('tr[data-dept-id="'+ jwt.userId+'"]').first();
		var todoCfOpn = ($tr.find('textarea[name="todoCfOpn"]').val() ?? '').trim();
			// 조건에 맞는 첫 번째 tr의 data-todokey 값
		const todoKey = $tr.attr('data-todokey');
		if (todoCfOpn == '' ) {
			customAlert('결재의견에 보완요청사항을 입력하고 보완요청 바랍니다.');
			return false;
		}
		var paramMap = {
				  userId 		: jwt.userId
				, todoKey 		: todoKey
				, todoCfOpn 	: todoCfOpn
				, pgmId 		: "WB2001P01"
		}
		postAjaxSync("/user/wb/wb20/insertApprovalMemoComment", paramMap, null, function(data){
			var list = data.result;
			if (list != undefined) {
//			    $.each(list, function (key, val) {
//			        if ($('#mForm #' + key)[0]) {
//			            if (key == "todoDiv2CodeNm"){
//			                $('.tit').text(val +' 보기');
//			            }
//			            $('#mForm #' + key).val(val);
//			         }
//			    });
			}
			if(data.resultCode == 200){
				list.creatPgm = "WB2001P01";
				list.pgmId = "WB2001P01";
				list.bigo = "보완요청";
				sendTodoFinal(list);
			} else {
				customAlert("보완요청 처리중 오류가 있습니다.  전산실 확인 바랍니다.");
			}
		});

		return true;
	}


	var kakaoErr = [];

	// PM51/PM07/PM08/... 순차결재 전용 division 매핑: 신청부서(개인) 결재구분 -> 관리부서 결재구분
	var PM51_SEQUENTIAL_DIV_MAP = {
		'TODODIV2190': 'TODODIV2191', // 출장신청서
		'TODODIV2200': 'TODODIV2201'  // 출장복명서
	};
	var PM51_SEQUENTIAL_TITLE = {
		'TODODIV2190': '출장신청서', 'TODODIV2191': '출장신청서',
		'TODODIV2200': '출장복명서', 'TODODIV2201': '출장복명서',
		'TODODIV2300': '휴가신청서',                          // PM07 추가
		'TODODIV2410': '휴일대체근무 신청서',                // PM08 신청 추가
		'TODODIV2420': '휴일대체근무 결과보고서'             // PM08 결과 추가
	};

	//최종결재시 결재완료 최초작성자(1번)에게 전송
	function sendTodoFinal(param) {
        // 출장 결재 알림은 AM 백엔드에서 처리한다.
        if (/^TODODIV(219[01]|220[01])$/.test(param.todoDiv2CodeId)) return;
        //message load
        if (kakaoErr.length == 0) {
	        var paramObj = {
	            "userId" : jwt.userId
	            , "codeKind" : "KAKAOMSG"
	        };
	        postAjaxSync("/user/sm/sm02/selectCurrToday", paramObj, null, function(data) {
	            if(data.resultList.length > 0 ) {
	                kakaoErr = data.resultList;
	            }
	        });
        }

		//TODO 결재완료 알림톡
		let paramSend = {
				"tmplatDiv"		  : "TMPLATDIV05"				//발송템플릿관리번호
				, "todoDiv1CodeId": param.todoDiv1CodeId		//공통코드 해당업무 - 결재
				, "todoDiv2CodeId": param.todoDiv2CodeId		//공통코드 해당업무 - 결재 - 발주서
				, "todoDiv1CodeNm": "결재"						//공통코드 해당업무 - 결재 - 발주서
				, "todoDiv2CodeNm": param.todoDiv2CodeNm  		//공통코드 해당업무 - 결재 - 발주서 -- 템플릿 승인 후에는 삭제요망
				, "sanctnDiv2"	  : "결재"						//템플릿 결재구분2    #{sanctnDiv2} 처리 바랍니다.
				, "todoNo"	   	  : param.todoNo
				, "clntCd"		  : "1"							//발신회사는 로그인사용자 회사
				, "creatPgm"	  : param.pgmId
				, "sanctnSn"	  : "1"							//결재순번 1번을 결재상신자로 본다
				, "todoKey"		  : param.todoKey				//결재 고유 등록번호
				, "todoTitl"	  : param.todoTitl
				, "bigo"		  : (param?.bigo ?? '').trim()	//list.bigo = "보완요청";  결제 버튼 보완요청 처리시에만 전달됨
		}
		commKaKaoSendTodo(paramSend);

		// PM51/PM07/PM08/... 순차결재 대상: 다음 차례 결재자에게 결재요청 알림톡 발송.
		// 보완요청(bigo)건은 실제 결재완료가 아니므로(같은 차례가 유지됨) 대상에서 제외한다.
		var pm51Bigo = (param?.bigo ?? '').trim();
		var isSeqTarget = param.todoDiv2CodeId === 'TODODIV2190' || param.todoDiv2CodeId === 'TODODIV2191'
		              || param.todoDiv2CodeId === 'TODODIV2200' || param.todoDiv2CodeId === 'TODODIV2201'
		              || param.todoDiv2CodeId === 'TODODIV2300'
		              || param.todoDiv2CodeId === 'TODODIV2410' || param.todoDiv2CodeId === 'TODODIV2420';
		if (!pm51Bigo && isSeqTarget) {
			var pm51HasNext = notifyPm51NextApprover(param.todoNo, param.todoDiv2CodeId, param.pgmId);
			if (!pm51HasNext && PM51_SEQUENTIAL_DIV_MAP.hasOwnProperty(param.todoDiv2CodeId)) {
				// 방금 신청부서(개인) 결재가 모두 완료됨 -> 관리부서 결재 1번 순번에게 시작 알림
				notifyPm51NextApprover(param.todoNo, PM51_SEQUENTIAL_DIV_MAP[param.todoDiv2CodeId], param.pgmId);
			}
		}
	}


	// 지정된 todoNo/todoDiv2CodeId 결재선에서 아직 미완료(sanctnSttus!=='Y')인 최소 순번(sanctnSn) 결재자를 찾아
	// "결재 요청" 알림톡을 발송한다. 대상이 없으면(=해당 구분 결재가 모두 완료) false, 발송했으면 true를 반환한다.
	// (PM51/PM07/PM08/... 공용) customMessage: 선택 인자. 있으면 해당 본문으로 발송, 없으면 기존 템플릿 사용.
	function notifyPm51NextApprover(todoNo, todoDiv2CodeId, pgmId, customMessage) {
        if (/^TODODIV(219[01]|220[01])$/.test(todoDiv2CodeId)) return false;
		if (!todoNo || !todoDiv2CodeId) return false;
		var rows = [];
		postAjaxSync("/user/wb/wb20/selectGetApprovalList", { todoNo: todoNo, todoDiv2CodeId: todoDiv2CodeId }, null, function(data) {
			rows = data.resultList || [];
		});
		var nextRow = null;
		$.each(rows, function(idx, row) {
			if (row.sanctnSttus === 'Y') return;
			var sn = Number(row.sanctnSn || 0);
			if (!sn) return;
			if (!nextRow || sn < Number(nextRow.sanctnSn || 0)) nextRow = row;
		});
		if (!nextRow) return false;
		sendPm51ApprovalRequestKakao(todoNo, todoDiv2CodeId, nextRow.sanctnSn, pgmId, customMessage);
		return true;
	}

	// PM51/PM07/PM08/... 공용 "결재 요청" 알림톡 - PM5101P01.html/PM5102P01.html의 kakaoTodo()와 동일한 방식(복수 대상 조회 + TMPLATDIV02)으로
	// 특정 순번(sanctnSn) 한 명에게만 발송한다.
	// customMessage: 선택 인자. 있으면 해당 본문으로 발송, 없으면 DB 템플릿(messageDesc) 사용.
	function sendPm51ApprovalRequestKakao(todoNo, todoDiv2CodeId, sanctnSn, pgmId, customMessage) {
		var clntNm = (jwt.coCd == "GUN") ? "(주)건양ITT" : "트루넷";
		var teleNo = "051-312-2400";
		postAjaxSync("/user/wb/wb24/selectMemberTelNo", { coCd: jwt.coCd, userId: jwt.userId }, null, function(data) {
			if (data.result && data.result[0] && data.result[0].telNo) teleNo = data.result[0].telNo;
		});

		var reqParam = {
			tmplatDiv: "TMPLATDIV02", coCd: jwt.coCd,
			todoDiv1CodeId: "TODODIV20", todoDiv2CodeId: todoDiv2CodeId,
			todoDiv1CodeNm: "결재",
			title: PM51_SEQUENTIAL_TITLE[todoDiv2CodeId] || "결재",
			sanctnDiv2: "결재", todoNo: todoNo, clntCd: "1", clntNm: clntNm,
			ordrgMngNm: jwt.userNm, ordrgMngTelNo: teleNo, creatPgm: pgmId || "WB2001P01",
			chkSentYn: "Y", sanctnSn: sanctnSn
		};

		var sendList = [];
		postAjaxSync("/user/bm/bm18/selectMaxMessageIdTodo", reqParam, null, function(data) {
			sendList = data.resultList || [];
		});

		$.each(sendList, function(idx, sendObj) {
			var mobile = sendObj.telNo;
			var talkMessage = customMessage || sendObj.messageDesc;
			if (!mobile || !talkMessage) return;
			reqParam.rcvId = sendObj.todoId;
			reqParam.rcvNm = sendObj.name;
			reqParam.nameTo = sendObj.name;
			reqParam.todoDiv2CodeNm = sendObj.todoTitl;
			reqParam.sendDt = sendObj.sendDt;

			var message = talkMessage;
			Array.from(message.matchAll(/\{(.*?)\}/g), function(m) { return m[1]; }).forEach(function(compKey) {
				if (compKey && reqParam[compKey] !== undefined) {
					message = message.replaceAll('#{' + compKey + '}', reqParam[compKey]);
				}
			});

			var talkParam = { authToken: "e/eDfZOFCsrBqadaECQ0+g==", serverName: "gyitt2400", paymentType: "P" };
			var talkBody = {
				service: "2310086157", messageId: sendObj.maxMessageId,
				title: reqParam.title, message: message, mobile: mobile, template: "10003"
			};
			kakaoSendReal(JSON.stringify(talkBody), talkParam, reqParam);
		});
	}
}
