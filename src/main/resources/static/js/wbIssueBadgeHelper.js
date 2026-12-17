/**
 * 문제/이슈 뱃지·툴팁 공통 헬퍼 (단일 원본)
 * - 적용 화면: WB2101M02, WB2101M03, WB2201M02, WB0701M01, CM1003M01, CM1006M01
 * - 상태 판정(isResolved / getTrafficLight) 및 툴팁 내 문제 행 클릭 시 최종 진행 단계 모달 오픈을
 *   전 화면에서 100% 동일하게 보장한다.
 */
(function (window, $) {
	if (window.WbIssueBadgeHelper) return;

	function escAttr(val) {
		if (val === null || val === undefined) return "";
		return String(val)
			.replace(/&/g, "&amp;")
			.replace(/</g, "&lt;")
			.replace(/>/g, "&gt;")
			.replace(/"/g, "&quot;")
			.replace(/'/g, "&#39;");
	}

	function injectStyle() {
		if (document.getElementById("wbIssueBadgeHelperStyle")) return;
		var style = document.createElement("style");
		style.id = "wbIssueBadgeHelperStyle";
		style.textContent = ".wb-issue-popover .popover-issue-row[data-iss-no] { cursor: pointer; transition: background-color 0.12s ease; }\n"
			+ ".wb-issue-popover .popover-issue-row[data-iss-no]:hover { background-color: #eff6ff; border-radius: 3px; }\n";
		(document.head || document.documentElement).appendChild(style);
	}

	function isResolved(iss) {
		if (!iss) return false;
		var reqNo = String(iss.reqNo || "").trim();
		var issSts = String(iss.issSts || "").trim();
		var reqSt = String(iss.reqSt || "").trim();
		if (reqNo) {
			return (reqSt === "REQST03" || issSts === "REQST03");
		}
		return (issSts === "ISSSTS03");
	}

	function getTrafficLight(iss) {
		var reqNo = String((iss && iss.reqNo) || "").trim();
		var issSts = String((iss && iss.issSts) || "").trim();
		var reqSt = String((iss && iss.reqSt) || "").trim();
		var hasReqResult = Boolean(
			iss && (iss.sameTimeResult === "Y" || iss.rsltYn === "Y" || String(iss.rsltNo || "").trim())
		);

		if (reqNo) {
			if (reqSt === "REQST03" || issSts === "REQST03") {
				return { color: "#2563eb", bg: "#dbeafe", text: "#1e40af", label: "발주요청결과 완료" };
			}
			if (hasReqResult) {
				return { color: "#0d9488", bg: "#ccfbf1", text: "#115e59", label: "발주요청결과 진행중" };
			}
			return { color: "#2e8b57", bg: "#dcfce7", text: "#166534", label: "요인별 발주요청 진행중" };
		}
		if (issSts === "ISSSTS03") {
			return { color: "#2563eb", bg: "#dbeafe", text: "#1e40af", label: "문제조치 완료" };
		}
		if (issSts === "ISSSTS02" || issSts === "ISSSTS04" || (iss && (iss.actCnts || iss.acteDt))) {
			return { color: "#f59e0b", bg: "#fef3c7", text: "#92400e", label: "문제처리 진행중" };
		}
		return { color: "#dc2626", bg: "#fee2e2", text: "#991b1b", label: "접수" };
	}

	function buildRowOpenTag(iss) {
		var issNo = (iss && (iss.issNo || iss.workRptNo)) || "";
		var reqFileTrgtKey = (iss && (iss.reqFileTrgtKey || iss.resFileTrgtKey)) || "";
		return '<div class="popover-issue-row" style="cursor:pointer;"'
			+ ' data-iss-no="' + escAttr(issNo) + '"'
			+ ' data-sales-cd="' + escAttr(iss && iss.salesCd) + '"'
			+ ' data-co-cd="' + escAttr(iss && iss.coCd) + '"'
			+ ' data-file-trgt-key="' + escAttr(iss && iss.fileTrgtKey) + '"'
			+ ' data-gubun="' + escAttr(iss && iss.gubun) + '"'
			+ ' data-job-div="' + escAttr(iss && iss.jobDiv) + '"'
			+ ' data-wbs-plan-no="' + escAttr(iss && iss.wbsPlanNo) + '"'
			+ ' data-wbs-rslts-no="' + escAttr(iss && iss.wbsRsltsNo) + '"'
			+ ' data-req-no="' + escAttr(iss && iss.reqNo) + '"'
			+ ' data-req-file-trgt-key="' + escAttr(reqFileTrgtKey) + '"'
			+ ' data-req-st="' + escAttr(iss && iss.reqSt) + '"'
			+ ' data-rslt-no="' + escAttr(iss && iss.rsltNo) + '"'
			+ ' data-rslt-yn="' + escAttr(iss && iss.rsltYn) + '"'
			+ ' data-same-time-result="' + escAttr(iss && iss.sameTimeResult) + '"'
			+ ' title="클릭 시 최종 진행 단계 상세 열기">';
	}

	function extractRowMeta($row, fallbackCoCd) {
		return {
			issNo:          $row.attr("data-iss-no") || "",
			salesCd:        $row.attr("data-sales-cd") || "",
			coCd:           $row.attr("data-co-cd") || fallbackCoCd || (typeof jwt !== "undefined" && jwt ? jwt.coCd : "") || "GUN",
			fileTrgtKey:    $row.attr("data-file-trgt-key") || "",
			gubun:          $row.attr("data-gubun") || "",
			jobDiv:         $row.attr("data-job-div") || "",
			wbsPlanNo:      $row.attr("data-wbs-plan-no") || "",
			wbsRsltsNo:     $row.attr("data-wbs-rslts-no") || "",
			reqNo:          $row.attr("data-req-no") || "",
			reqFileTrgtKey: $row.attr("data-req-file-trgt-key") || "",
			reqSt:          $row.attr("data-req-st") || "",
			rsltNo:         $row.attr("data-rslt-no") || "",
			rsltYn:         $row.attr("data-rslt-yn") || "",
			sameTimeResult: $row.attr("data-same-time-result") || ""
		};
	}

	function resolveTargetAuth(targetMenuId) {
		try {
			var raw = localStorage.getItem("authArr");
			var arr = raw ? JSON.parse(raw) : null;
			var authMap = (arr && arr[0]) ? arr[0] : null;
			var path = window.location.pathname || "";
			var currMenuId = path.substring(path.lastIndexOf("/") + 1, path.lastIndexOf("."));
			if (authMap && currMenuId && authMap[currMenuId] !== undefined) {
				return { ok: true, needExplicitMenu: false };
			}
			if (!authMap || authMap[targetMenuId] === undefined) {
				alert("[" + targetMenuId + "] 상세 조회 권한이 없습니다.");
				return { ok: false, needExplicitMenu: false };
			}
			return { ok: true, needExplicitMenu: true };
		} catch (e) {
			alert("권한 정보를 확인할 수 없습니다. 다시 로그인해 주세요.");
			return { ok: false, needExplicitMenu: false };
		}
	}

	function openFinalStageDetail(meta, fallbackCoCd) {
		if (!meta || (!meta.issNo && !meta.reqNo && !meta.fileTrgtKey)) return;

		var reqNo = $.trim(meta.reqNo || "");
		var rsltNo = $.trim(meta.rsltNo || "");
		var sameTimeResult = $.trim(meta.sameTimeResult || "");
		var hasReqResult = Boolean(sameTimeResult === "Y" || meta.rsltYn === "Y" || rsltNo);
		var targetCoCd = meta.coCd || fallbackCoCd || (typeof jwt !== "undefined" && jwt ? jwt.coCd : "") || "GUN";
		var isWorkRpt = (meta.jobDiv === "작업일보" || meta.gubun === "일보");

		var targetMenuId = isWorkRpt ? "PM0101M01" : (reqNo ? "QM0101M01" : "WB2401M01");
		var authCheck = resolveTargetAuth(targetMenuId);
		if (!authCheck.ok) return;

		var popupUrl = "";
		var modalTitle = "";
		var paramObj = {};
		var modalW = 1200;
		var modalH = 870;

		if (isWorkRpt) {
			popupUrl = "/static/html/user/pm/pm01/PM0101P01.html";
			modalTitle = "";
			modalW = 750;
			modalH = 560;
			paramObj = {
				"actionType":  "I",
				"fileTrgtKey": meta.fileTrgtKey || "",
				"coCd":        targetCoCd,
				"userId":      (typeof jwt !== "undefined" && jwt) ? jwt.userId : "",
				"pgmId":       "PM0101M01"
			};
		} else if (reqNo) {
			modalW = 1600;
			modalH = 870;
			paramObj = {
				"actionType":  "U",
				"fileTrgtKey": meta.reqFileTrgtKey || "",
				"coCd":        targetCoCd,
				"userId":      (typeof jwt !== "undefined" && jwt) ? jwt.userId : "",
				"userName":    (typeof jwt !== "undefined" && jwt) ? jwt.userNm : "",
				"empNo":       (typeof jwt !== "undefined" && jwt) ? jwt.empNo : "",
				"deptId":      (typeof jwt !== "undefined" && jwt) ? jwt.deptId : "",
				"levelCd":     (typeof jwt !== "undefined" && jwt) ? jwt.levelCd : "",
				"issNo":       meta.issNo || "",
				"reqNo":       reqNo,
				"reqSt":       meta.reqSt || "",
				"rsltYn":      meta.rsltYn || "",
				"rsltNo":      rsltNo,
				"pgmId":       "QM0101M01"
			};
			if (hasReqResult && sameTimeResult !== "Y" && rsltNo) {
				popupUrl = "/static/html/user/qm/qm01/QM0101P03.html";
				modalTitle = "요인별 발주 및 출장결과 (" + rsltNo + ")";
			} else {
				popupUrl = "/static/html/user/qm/qm01/QM0101P01.html";
				modalTitle = "요인별 발주 및 출장요청 (" + reqNo + ")";
			}
		} else {
			var isRslts = (meta.gubun === "실적" || !!meta.wbsRsltsNo);
			popupUrl = isRslts
				? "/static/html/user/wb/wb24/WB2401P11.html"
				: "/static/html/user/wb/wb24/WB2401P01.html";
			modalTitle = (isRslts ? "WBS 실적이슈 상세 (" : "WBS 계획이슈 상세 (") + meta.issNo + ")";
			paramObj = {
				"actionType":     "I",
				"coCd":           targetCoCd,
				"issFileTrgtKey": meta.fileTrgtKey || "",
				"fileTrgtKey":    meta.fileTrgtKey || "",
				"issNo":          meta.issNo || "",
				"salesCd":        meta.salesCd || "",
				"wbsPlanNo":      meta.wbsPlanNo || "",
				"wbsRsltsNo":     meta.wbsRsltsNo || ""
			};
		}

		if (authCheck.needExplicitMenu) {
			paramObj.authMenuId = targetMenuId;
			paramObj.parentMenuId = targetMenuId;
		}

		try {
			if (typeof openSecondModal === "function" && typeof modalStack !== "undefined" && modalStack.size() > 0) {
				openSecondModal(popupUrl, modalW, modalH, modalTitle, paramObj, function () {});
			} else if (typeof openModal === "function") {
				openModal(popupUrl, modalW, modalH, modalTitle, paramObj, function () {});
			}
		} catch (e) {
			console.error("이슈 최종 단계 팝업 오픈 실패:", e);
		}
	}

	function bindDefaultRowClick() {
		injectStyle();
		$(document).off("click.wbIssueBadgeRow").on("click.wbIssueBadgeRow", "#wbIssuePopover .popover-issue-row[data-iss-no]", function (e) {
			e.stopPropagation();
			var $row = $(this);
			var meta = extractRowMeta($row, $("#coCd_S").val());
			if (typeof window.hideWbIssuePopover === "function") {
				window.hideWbIssuePopover();
			} else {
				$("#wbIssuePopover").hide();
			}
			openFinalStageDetail(meta, $("#coCd_S").val());
		});
	}

	$(bindDefaultRowClick);

	window.WbIssueBadgeHelper = {
		isResolved: isResolved,
		getTrafficLight: getTrafficLight,
		buildRowOpenTag: buildRowOpenTag,
		extractRowMeta: extractRowMeta,
		openFinalStageDetail: openFinalStageDetail
	};
})(window, jQuery);
