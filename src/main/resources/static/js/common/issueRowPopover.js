/* =========================================================================
 * 그리드 행 마우스 호버 상세 툴팁 팝오버 공통 모듈 (BM1901M01 표준)
 * 대상 화면: CM1001M01 / CM1002M01 (ordrg-grid) 등
 * ========================================================================= */
(function(window, $) {
	'use strict';

	function escapeHtml(text) {
		if (text === null || text === undefined) return "";
		return String(text)
			.replace(/&/g, "&amp;")
			.replace(/</g, "&lt;")
			.replace(/>/g, "&gt;")
			.replace(/"/g, "&quot;")
			.replace(/'/g, "&#39;");
	}

	function positionPopover(e, $pop) {
		if (!$pop || !$pop.is(":visible")) return;

		var mouseX = e.clientX || (e.originalEvent ? e.originalEvent.clientX : 0);
		var mouseY = e.clientY || (e.originalEvent ? e.originalEvent.clientY : 0);

		var popW = $pop.outerWidth() || 300;
		var popH = $pop.outerHeight() || 200;
		var winW = $(window).width();
		var winH = $(window).height();

		var posX = mouseX + 15;
		var posY = mouseY + 15;

		if (posX + popW > winW - 10) {
			posX = mouseX - popW - 15;
		}
		if (posY + popH > winH - 10) {
			posY = mouseY - popH - 15;
		}
		if (posX < 10) posX = 10;
		if (posY < 10) posY = 10;

		$pop.css({
			"top": posY + "px",
			"left": posX + "px"
		});
	}

	function formatDateStr(val) {
		if (val === null || val === undefined || val === "") return "";
		var rawStr = String(val).trim();
		if (typeof val === "number" || /^\d{12,13}$/.test(rawStr)) {
			var ts = Number(val);
			if (!isNaN(ts)) {
				if (typeof window.moment === "function") {
					return window.moment(ts).format("YYYY-MM-DD");
				}
				var d = new Date(ts);
				if (!isNaN(d.getTime())) {
					var m = d.getMonth() + 1;
					var day = d.getDate();
					return d.getFullYear() + "-" + (m < 10 ? "0" + m : m) + "-" + (day < 10 ? "0" + day : day);
				}
			}
		}
		if (/^\d{8}$/.test(rawStr)) {
			return rawStr.slice(0, 4) + "-" + rawStr.slice(4, 6) + "-" + rawStr.slice(6, 8);
		}
		if (/^\d{4}-\d{2}-\d{2}/.test(rawStr)) {
			return rawStr.slice(0, 10);
		}
		if (typeof window.moment === "function") {
			var parsed = window.moment(rawStr);
			if (parsed.isValid()) return parsed.format("YYYY-MM-DD");
		}
		return rawStr;
	}

	function formatSignStatus(label, status) {
		if (!status) return null;
		if (status === "Y") return label + ':<span style="color:#1a73e8;font-weight:600;">승인</span>';
		if (status === "N") return label + ':<span style="color:#d93025;font-weight:600;">반려</span>';
		return label + ':<span style="color:#888;">진행</span>';
	}

	function resolveStageBadgeStyle(kind) {
		if (kind === "done") return { bg: "#dbeafe", color: "#1e40af", border: "#93c5fd" };
		if (kind === "progress") return { bg: "#dcfce7", color: "#15803d", border: "#86efac" };
		if (kind === "draft") return { bg: "#fef3c7", color: "#92400e", border: "#fcd34d" };
		if (kind === "reject") return { bg: "#fee2e2", color: "#b91c1c", border: "#fca5a5" };
		return { bg: "#f1f5f9", color: "#64748b", border: "#cbd5e1" };
	}

	function evalApprStageState(apprSts, isDoneFlag, suffix) {
		var sfx = suffix ? (" " + suffix) : "";
		if (apprSts === "반려") return { kind: "reject", text: "반려" + sfx };
		if (isDoneFlag || apprSts === "승인완료" || apprSts === "일괄승인") {
			return { kind: "done", text: "완료" + sfx };
		}
		if (apprSts && apprSts.indexOf("진행") >= 0) {
			return { kind: "progress", text: "진행중(" + apprSts.replace(" 진행", "") + ")" };
		}
		return { kind: "draft", text: "작성" + sfx };
	}

	function buildStagePipelineHtml(item, detail, isLoading) {
		var isNonWbsEntry = (item.gubun === "일보" || item.gubun === "프로젝트");
		if (isNonWbsEntry) return "";

		if (isLoading && !detail) {
			return '<div class="popover-stage-flow" style="justify-content:center; color:#64748b; font-size:10.5px;">'
			     + '  <i class="fa fa-spinner fa-spin" style="margin-right:5px;"></i>단계별 진행상태 확인 중...'
			     + '</div>';
		}

		var src = detail ? $.extend({}, item, detail) : item;
		var hasReqNo = Boolean(src.reqNo && String(src.reqNo).trim());
		var hasRsltNo = Boolean(src.rsltNo && String(src.rsltNo).trim());
		var hasActDirect = Boolean(src.actIssNo || (src.actCnts && String(src.actCnts).trim()) || (src.actApprSts && src.actApprSts !== "미상신"));

		// 1단계: 문제등록
		var s1Done = Boolean(hasReqNo || src.issSts === "ISSSTS03" || src.issApprSts === "승인완료" || src.acteDt);
		var s1;
		if (src.issApprSts === "반려") {
			s1 = { kind: "reject", text: "반려" };
		} else if (s1Done) {
			s1 = { kind: "done", text: "완료" };
		} else if (src.issApprSts && src.issApprSts.indexOf("진행") >= 0) {
			s1 = { kind: "progress", text: "진행중(" + src.issApprSts.replace(" 진행", "") + ")" };
		} else if (src.issSts === "ISSSTS02") {
			s1 = { kind: "progress", text: "진행중" };
		} else {
			s1 = { kind: "draft", text: "작성" };
		}

		// 2단계: 발주요청서 (발주 미발행 + 직접조치 등록 시 직접조치로 표시)
		var s2Label = "2. 발주요청서";
		var s2;
		if (hasReqNo) {
			var reqHasPendingOrReject = Boolean(src.reqApprSts === "반려" || (src.reqApprSts && src.reqApprSts.indexOf("진행") >= 0));
			var reqDone = !reqHasPendingOrReject && (src.reqSt === "REQST02" || src.reqSt === "REQST03" || src.reqApprSts === "승인완료");
			s2 = evalApprStageState(src.reqApprSts || "", reqDone, "");
		} else if (hasActDirect) {
			s2Label = "2. 문제결과(직접조치)";
			var actHasPendingOrReject = Boolean(src.actApprSts === "반려" || (src.actApprSts && src.actApprSts.indexOf("진행") >= 0));
			var actDone = !actHasPendingOrReject && Boolean(src.issSts === "ISSSTS03" || src.acteDt || src.actApprSts === "승인완료");
			s2 = evalApprStageState(src.actApprSts || "", actDone, "");
		} else {
			s2 = { kind: "none", text: "미작성" };
		}

		// 3단계: 발주요청서 결과 (발주 미발행 + 직접조치 흐름은 2단계로 종결)
		var showStep3 = !( !hasReqNo && hasActDirect );
		var s3Label = "3. 발주요청결과";
		var s3;
		if (!showStep3) {
			s3 = { kind: "none", text: "" };
		} else if (!hasReqNo || !hasRsltNo) {
			s3 = { kind: "none", text: "미작성" };
		} else if (src.sameTimeResult === "Y") {
			var sameHasPendingOrReject = Boolean(src.reqApprSts === "반려" || (src.reqApprSts && src.reqApprSts.indexOf("진행") >= 0));
			var sameDone = !sameHasPendingOrReject && (src.reqSt === "REQST03" || src.reqApprSts === "승인완료");
			s3 = evalApprStageState(src.reqApprSts || "", sameDone, "(일괄)");
		} else {
			var rsltHasPendingOrReject = Boolean(src.rsltApprSts === "반려" || (src.rsltApprSts && src.rsltApprSts.indexOf("진행") >= 0));
			var rsltDone = !rsltHasPendingOrReject && (src.reqSt === "REQST03" || src.rsltApprSts === "승인완료");
			s3 = evalApprStageState(src.rsltApprSts || "", rsltDone, "");
		}

		var steps = [
			{ label: "1. 문제등록", state: s1 },
			{ label: s2Label, state: s2 }
		];
		if (showStep3) {
			steps.push({ label: s3Label, state: s3 });
		}

		var activeIdx = 0;
		if (showStep3 && s3.kind !== "none") activeIdx = 2;
		else if (s2.kind !== "none") activeIdx = 1;
		else activeIdx = 0;

		var out = '<div class="popover-stage-flow">';
		for (var i = 0; i < steps.length; i++) {
			var st = steps[i];
			var sty = resolveStageBadgeStyle(st.state.kind);
			var activeCls = (i === activeIdx) ? " is-active" : "";
			var activeBorder = (i === activeIdx) ? ("border-color:" + sty.border + ";") : "";
			out += '<div class="popover-stage-step' + activeCls + '" style="' + activeBorder + '">'
			     + '  <div class="popover-stage-label">' + escapeHtml(st.label) + '</div>'
			     + '  <span class="popover-stage-state" style="background:' + sty.bg + '; color:' + sty.color + '; border:1px solid ' + sty.border + ';">'
			     +      escapeHtml(st.state.text)
			     + '  </span>'
			     + '</div>';
			if (i < steps.length - 1) {
				out += '<div class="popover-stage-arrow"><i class="fas fa-chevron-right"></i></div>';
			}
		}
		out += '</div>';
		return out;
	}

	function buildIssueRowPopoverHtml(rawItem, detail, isLoading) {
		var item = detail ? $.extend({}, rawItem, detail) : rawItem;
		var hasReqNo = Boolean(item.reqNo && String(item.reqNo).trim());
		var isNonWbsEntry = (item.gubun === "일보" || item.gubun === "프로젝트");
		var hasResult = Boolean(
			item.issSts === "ISSSTS03" ||
			item.issSts === "REQST03" ||
			item.reqSt === "REQST03" ||
			(item.actCnts && String(item.actCnts).trim()) ||
			(item.rsltActCnts && String(item.rsltActCnts).trim()) ||
			(!isNonWbsEntry && item.acteDt && String(item.acteDt).trim())
		);

		var titleText = item.issueTitle || item.issSj;
		var issueNo = item.workRptNo || item.issNo;
		var occurDt = formatDateStr(item.workRptDt) || formatDateStr(item.creatDttm) || formatDateStr(item.actsDt) || "-";
		var doneDt = formatDateStr(item.acteDt) || formatDateStr(item.reqDt) || "-";
		var writerNm = item.workRptIdNm || item.creatIdNm;
		var writerText = writerNm ? (writerNm + (item.workRptDeptNm ? " (" + item.workRptDeptNm + ")" : "")) : "";
		var actorText = item.actIdNm ? (item.actIdNm + (item.actDeptNm ? " (" + item.actDeptNm + ")" : "")) : "";
		var typeText = item.subCdNm || item.issDivNm;
		var stageParts = [];
		if (item.gubun) stageParts.push(item.gubun);
		if (item.codeIdNm) stageParts.push(item.codeIdNm);
		var stageText = stageParts.join(" / ");
		var contentText = item.workRptRmk || item.issCnts;
		var stagePipelineHtml = buildStagePipelineHtml(item, detail, isLoading);
		var actCause = item.measRst || item.rsltMeasRst;
		var actResult = item.actCnts || item.rsltActCnts;

		var html = "";

		if (hasResult) {
			if (hasReqNo) {
				var targetAppr = (item.sameTimeResult === "Y") ? (item.reqApprSts || "") : (item.rsltApprSts || "");
				var reqBadgeColor = "#1a73e8";
				var reqBadgeLabel = "발주요청 완료";
				if (targetAppr === "반려" || item.reqApprSts === "반려") {
					reqBadgeColor = "#c62828";
					reqBadgeLabel = (item.sameTimeResult === "Y") ? "일괄결재 반려" : "발주결과 반려";
				} else if ((targetAppr && targetAppr.indexOf("진행") >= 0) || (item.reqApprSts && item.reqApprSts.indexOf("진행") >= 0)) {
					reqBadgeColor = "#1558d6";
					reqBadgeLabel = (item.sameTimeResult === "Y") ? "일괄결재 진행중" : "발주결과 진행중";
				} else if (item.issSts !== "REQST03" && item.reqSt !== "REQST03" && item.issSts !== "ISSSTS03" && targetAppr !== "승인완료") {
					reqBadgeColor = "#1558d6";
					reqBadgeLabel = item.issStsNm ? ("발주요청 (" + item.issStsNm + ")") : "발주요청 진행중";
				}
				html += '<div class="popover-title" style="color: ' + reqBadgeColor + '; border-bottom: 2px solid ' + reqBadgeColor + ';">'
				      + '  <span><i class="fas fa-clipboard-check" style="margin-right: 5px;"></i>'
				      +    escapeHtml(titleText || "발주요청 결과") + '</span>'
				      + '  <span class="popover-badge" style="background: ' + reqBadgeColor + ';">' + escapeHtml(reqBadgeLabel) + '</span>'
				      + '</div>';
				html += stagePipelineHtml;

				if (item.salesCd) {
					html += '<div class="popover-item"><b>Sales Code:</b> ' + escapeHtml(item.salesCd) + '</div>';
				}
				if (stageText) {
					html += '<div class="popover-item"><b>구분/단계:</b> ' + escapeHtml(stageText) + '</div>';
				}
				html += '<div class="popover-item"><b>발주번호:</b> <span style="font-weight:600; color:#1a73e8;">' + escapeHtml(item.reqNo) + '</span></div>';
				html += '<div class="popover-item"><b>완료일자:</b> ' + escapeHtml(doneDt) + '</div>';
				if (actorText) {
					html += '<div class="popover-item"><b>조치담당자:</b> ' + escapeHtml(actorText) + '</div>';
				}
				if (item.vendCdNm) {
					html += '<div class="popover-item"><b>외주업체:</b> ' + escapeHtml(item.vendCdNm) + '</div>';
				}
				if (actCause) {
					html += '<div class="popover-divider"></div>';
					html += '<div class="popover-item"><b>조치원인:</b></div>';
					html += '<div class="popover-box" style="border-left-color: #6c757d;">' + escapeHtml(actCause) + '</div>';
				}
				if (actResult) {
					html += '<div class="popover-item"><b>조치결과:</b></div>';
					html += '<div class="popover-box" style="border-left-color: #1a73e8; color: #1a73e8; font-weight: 500;">' + escapeHtml(actResult) + '</div>';
				}
				if (item.actFdmtSolutNm || item.actFdmtSolutCnt) {
					html += '<div class="popover-divider"></div>';
					if (item.actFdmtSolutNm) {
						html += '<div class="popover-item"><b>근본원인:</b> ' + escapeHtml(item.actFdmtSolutNm) + '</div>';
					}
					if (item.actFdmtSolutCnt) {
						html += '<div class="popover-item"><b>예방대책:</b></div>';
						html += '<div class="popover-box" style="border-left-color: #f2994a;">' + escapeHtml(item.actFdmtSolutCnt) + '</div>';
					}
				}
				if (item.actMh || item.reqAmt) {
					html += '<div class="popover-divider"></div>';
					var costMh = [];
					if (item.actMh) costMh.push("공수: " + escapeHtml(item.actMh) + " M/H");
					if (item.reqAmt) costMh.push("비용: " + Number(item.reqAmt).toLocaleString() + "원");
					html += '<div class="popover-item"><b>투입실적:</b> ' + costMh.join(" / ") + '</div>';
				}
			} else {
				var actBadgeColor = "#1a73e8";
				var actBadgeLabel = "문제조치 완료";
				if (item.actApprSts === "반려") {
					actBadgeColor = "#c62828";
					actBadgeLabel = "문제결과 반려";
				} else if (item.actApprSts && item.actApprSts.indexOf("진행") >= 0) {
					actBadgeColor = "#1558d6";
					actBadgeLabel = "문제결과 진행중";
				} else if (item.issSts === "ISSSTS04") {
					actBadgeColor = "#b06000";
					actBadgeLabel = item.issStsNm || "문제진행상태";
				} else if (item.issSts !== "ISSSTS03" && item.actApprSts !== "승인완료" && !item.acteDt) {
					actBadgeColor = "#6c757d";
					actBadgeLabel = item.issStsNm || "문제조치 작성";
				}
				html += '<div class="popover-title" style="color: ' + actBadgeColor + '; border-bottom: 2px solid ' + actBadgeColor + ';">'
				      + '  <span><i class="fas fa-check-circle" style="margin-right: 5px;"></i>'
				      +    escapeHtml(titleText || "문제 조치결과") + '</span>'
				      + '  <span class="popover-badge" style="background: ' + actBadgeColor + ';">' + escapeHtml(actBadgeLabel) + '</span>'
				      + '</div>';
				html += stagePipelineHtml;

				if (item.salesCd) {
					html += '<div class="popover-item"><b>Sales Code:</b> ' + escapeHtml(item.salesCd) + '</div>';
				}
				if (stageText) {
					html += '<div class="popover-item"><b>구분/단계:</b> ' + escapeHtml(stageText) + '</div>';
				}
				if (issueNo) {
					html += '<div class="popover-item"><b>문제번호:</b> ' + escapeHtml(issueNo) + '</div>';
				}
				html += '<div class="popover-item"><b>완료일자:</b> ' + escapeHtml(formatDateStr(item.acteDt) || "-") + '</div>';
				if (writerText) {
					html += '<div class="popover-item"><b>작성자:</b> ' + escapeHtml(writerText) + '</div>';
				}
				if (actorText) {
					html += '<div class="popover-item"><b>조치담당자:</b> ' + escapeHtml(actorText) + '</div>';
				}
				if (actCause) {
					html += '<div class="popover-divider"></div>';
					html += '<div class="popover-item"><b>조치원인:</b></div>';
					html += '<div class="popover-box" style="border-left-color: #6c757d;">' + escapeHtml(actCause) + '</div>';
				}
				if (actResult) {
					html += '<div class="popover-item"><b>조치결과:</b></div>';
					html += '<div class="popover-box" style="border-left-color: #1a73e8; color: #1a73e8; font-weight: 500;">' + escapeHtml(actResult) + '</div>';
				}
				if (item.actFdmtSolutNm || item.actFdmtSolutCnt) {
					html += '<div class="popover-divider"></div>';
					if (item.actFdmtSolutNm) {
						html += '<div class="popover-item"><b>근본원인:</b> ' + escapeHtml(item.actFdmtSolutNm) + '</div>';
					}
					if (item.actFdmtSolutCnt) {
						html += '<div class="popover-item"><b>예방대책:</b></div>';
						html += '<div class="popover-box" style="border-left-color: #f2994a;">' + escapeHtml(item.actFdmtSolutCnt) + '</div>';
					}
				}
				if (item.actMh) {
					html += '<div class="popover-divider"></div>';
					html += '<div class="popover-item"><b>투입공수:</b> ' + escapeHtml(item.actMh) + ' M/H</div>';
				}
			}
		} else if (hasReqNo) {
			var reqBadgeText = item.issStsNm ? ("발주요청 (" + item.issStsNm + ")") : "발주요청 진행중";
			html += '<div class="popover-title" style="color: #28a745; border-bottom: 2px solid #28a745;">'
			      + '  <span><i class="fas fa-file-invoice" style="margin-right: 5px;"></i>'
			      +    escapeHtml(titleText || "발주요청 진행중") + '</span>'
			      + '  <span class="popover-badge" style="background: #28a745;">' + escapeHtml(reqBadgeText) + '</span>'
			      + '</div>';
			html += stagePipelineHtml;

			if (item.salesCd) {
				html += '<div class="popover-item"><b>Sales Code:</b> ' + escapeHtml(item.salesCd) + '</div>';
			}
			if (stageText) {
				html += '<div class="popover-item"><b>구분/단계:</b> ' + escapeHtml(stageText) + '</div>';
			}
			html += '<div class="popover-item"><b>발주번호:</b> <span style="font-weight:600; color:#28a745;">' + escapeHtml(item.reqNo) + '</span></div>';

			if (item.reqDt || item.custReqDt) {
				var reqDtStr = formatDateStr(item.reqDt) || "-";
				var custReqDtStr = formatDateStr(item.custReqDt);
				if (custReqDtStr) reqDtStr += " (고객요구: " + custReqDtStr + ")";
				html += '<div class="popover-item"><b>사내완료일:</b> ' + escapeHtml(reqDtStr) + '</div>';
			} else {
				html += '<div class="popover-item"><b>발생일자:</b> ' + escapeHtml(occurDt) + '</div>';
			}

			if (writerText) {
				html += '<div class="popover-item"><b>작성자:</b> ' + escapeHtml(writerText) + '</div>';
			}
			if (actorText) {
				html += '<div class="popover-item"><b>조치담당자:</b> ' + escapeHtml(actorText) + '</div>';
			}
			if (item.vendCdNm) {
				html += '<div class="popover-item"><b>외주업체:</b> ' + escapeHtml(item.vendCdNm) + '</div>';
			}
			if (typeText) {
				html += '<div class="popover-item"><b>장애유형:</b> ' + escapeHtml(typeText) + '</div>';
			}
			if (contentText) {
				html += '<div class="popover-divider"></div>';
				html += '<div class="popover-item"><b>발주요청 내용:</b></div>';
				html += '<div class="popover-box" style="border-left-color: #28a745;">' + escapeHtml(contentText) + '</div>';
			}

			var signParts = [
				formatSignStatus("연구소", item.labSts),
				formatSignStatus("구매", item.purSts),
				formatSignStatus("생산", item.prdSts),
				formatSignStatus("직접", item.outSts)
			].filter(Boolean);
			if (signParts.length > 0) {
				html += '<div class="popover-divider"></div>';
				html += '<div class="popover-item"><b>결재현황:</b> ' + signParts.join("&nbsp;&nbsp;") + '</div>';
			}
		} else {
			var isProgress = (item.issSts === "ISSSTS02" || item.issStsNm === "진행중");
			var badgeBg = isProgress ? "#6c757d" : "#d93025";
			var badgeText = item.issStsNm || (isProgress ? "문제처리 진행" : "접수");

			html += '<div class="popover-title" style="color: ' + badgeBg + '; border-bottom: 2px solid ' + badgeBg + ';">'
			      + '  <span><i class="fas fa-exclamation-triangle" style="margin-right: 5px;"></i>'
			      +    escapeHtml(titleText || "문제등록") + '</span>'
			      + '  <span class="popover-badge" style="background: ' + badgeBg + ';">' + escapeHtml(badgeText) + '</span>'
			      + '</div>';
			html += stagePipelineHtml;

			if (item.salesCd) {
				html += '<div class="popover-item"><b>Sales Code:</b> ' + escapeHtml(item.salesCd) + '</div>';
			}
			if (stageText) {
				html += '<div class="popover-item"><b>구분/단계:</b> ' + escapeHtml(stageText) + '</div>';
			}
			if (issueNo) {
				html += '<div class="popover-item"><b>문제번호:</b> ' + escapeHtml(issueNo) + '</div>';
			}
			html += '<div class="popover-item"><b>발생일자:</b> ' + escapeHtml(occurDt) + '</div>';
			if (writerText) {
				html += '<div class="popover-item"><b>작성자:</b> ' + escapeHtml(writerText) + '</div>';
			}
			if (actorText) {
				html += '<div class="popover-item"><b>조치담당자:</b> ' + escapeHtml(actorText) + '</div>';
			}
			if (typeText) {
				html += '<div class="popover-item"><b>장애유형:</b> ' + escapeHtml(typeText) + '</div>';
			}
			if (item.clntNm || item.clntPjtNm || item.eqpNm) {
				var pjtEqp = (item.clntNm || "") + (item.clntPjtNm ? " [" + item.clntPjtNm + "]" : "") + (item.eqpNm ? " / " + item.eqpNm : "");
				html += '<div class="popover-item"><b>고객/설비:</b> ' + escapeHtml(pjtEqp) + '</div>';
			}
			if (contentText) {
				html += '<div class="popover-divider"></div>';
				html += '<div class="popover-item"><b>문제등록 내용:</b></div>';
				html += '<div class="popover-box" style="border-left-color: ' + badgeBg + ';">' + escapeHtml(contentText) + '</div>';
			}
		}

		return html;
	}

	function buildTodoRowPopoverHtml(item) {
		var div1 = item.todoDiv1CodeNm || "";
		var div2 = item.todoDiv2CodeNm || "";
		var isPending = (typeof window.checkSequentialPending === "function") && window.checkSequentialPending(item);

		var themeColor = "#d93025";
		var iconClass = "fa-exclamation-triangle";
		var badgeText = div2 || "문제현황";

		if (div1 === "결재") {
			iconClass = "fa-file-signature";
			if (isPending) {
				themeColor = "#d9534f";
				badgeText = "이전결재 미결";
			} else {
				themeColor = "#5cb85c";
				badgeText = "즉시결재 가능";
			}
		} else if (div1 === "공유") {
			iconClass = "fa-share-alt";
			themeColor = "#0275d8";
			badgeText = "공유건";
		}

		var titleHead = (div1 ? ("[" + div1 + "] ") : "") + (div2 || "To-Do");
		var docNo = item.shwTodoNo || item.todoNo;
		var mainText = item.todoDisplayTitl || item.todoTitl;

		var html = "";
		html += '<div class="popover-title" style="color: ' + themeColor + '; border-bottom: 2px solid ' + themeColor + ';">'
		      + '  <span><i class="fas ' + iconClass + '" style="margin-right: 5px;"></i>'
		      +    escapeHtml(titleHead) + '</span>'
		      + '  <span class="popover-badge" style="background: ' + themeColor + ';">' + escapeHtml(badgeText) + '</span>'
		      + '</div>';

		if (item.salesCd) {
			html += '<div class="popover-item"><b>Sales Code:</b> ' + escapeHtml(item.salesCd) + '</div>';
		}
		if (item.ordrsNo) {
			html += '<div class="popover-item"><b>수주번호:</b> ' + escapeHtml(item.ordrsNo) + '</div>';
		}
		if (docNo) {
			html += '<div class="popover-item"><b>관리번호:</b> <span style="font-weight:600; color:' + themeColor + ';">' + escapeHtml(docNo) + '</span></div>';
		}
		if (div1 === "결재" && item.sanctnSn) {
			html += '<div class="popover-item"><b>결재순번:</b> ' + escapeHtml(item.sanctnSn) + '차'
			      + (item.beforeNotConfirm > 0 ? ' (선행 미결 ' + escapeHtml(item.beforeNotConfirm) + '건)' : '') + '</div>';
		}
		if (item.creatNm) {
			html += '<div class="popover-item"><b>요청자:</b> ' + escapeHtml(item.creatNm) + '</div>';
		}
		if (item.creatDttm) {
			html += '<div class="popover-item"><b>요청일자:</b> ' + escapeHtml(formatDateStr(item.creatDttm)) + '</div>';
		}
		if (item.todoNm) {
			html += '<div class="popover-item"><b>대상자:</b> ' + escapeHtml(item.todoNm) + '</div>';
		}
		if (item.dudtIntendDt) {
			html += '<div class="popover-item"><b>납기예정일:</b> ' + escapeHtml(formatDateStr(item.dudtIntendDt)) + '</div>';
		}
		if (mainText) {
			html += '<div class="popover-divider"></div>';
			html += '<div class="popover-item"><b>제목/내용:</b></div>';
			html += '<div class="popover-box" style="border-left-color: ' + themeColor + ';">' + escapeHtml(mainText) + '</div>';
		}
		if (item.workRptRmk && item.workRptRmk !== mainText) {
			html += '<div class="popover-item"><b>상세내용:</b></div>';
			html += '<div class="popover-box" style="border-left-color: #6c757d;">' + escapeHtml(item.workRptRmk) + '</div>';
		}
		if (item.todoCfOpn) {
			html += '<div class="popover-item"><b>확인의견:</b></div>';
			html += '<div class="popover-box" style="border-left-color: #3b62b1;">' + escapeHtml(item.todoCfOpn) + '</div>';
		}

		return html;
	}

	window.bindIssueRowPopover = function(options) {
		var opts = options || {};
		var gridSelector = opts.gridSelector || '[data-ax5grid="ordrg-grid"]';
		var getGridView = opts.getGridView;
		var popoverId = opts.popoverId || 'issueRowPopover';
		var mode = opts.mode || 'issue';
		var ns = '.issueRowPopover_' + popoverId;
		var rowSelector = gridSelector + " [data-ax5grid-panel*='body'] tr[data-ax5grid-tr-data-index]";
		var progressCache = {};
		var currentHoverKey = null;
		var lastMouseEvent = null;

		function hidePopover() {
			currentHoverKey = null;
			$("#" + popoverId).hide();
		}

		function showPopover(e, dindex) {
			if (dindex === undefined || dindex === null || dindex === "") return;
			var gv = (typeof getGridView === "function") ? getGridView() : null;
			if (!gv || !gv.target || !gv.target.list) return;
			var item = gv.target.list[dindex];
			if (!item) return;

			lastMouseEvent = e;
			var $pop = $("#" + popoverId);
			if ($pop.length === 0) {
				$pop = $('<div id="' + popoverId + '" class="issue-row-popover"></div>');
				$("body").append($pop);
			}

			if (mode === 'todo') {
				$pop.html(buildTodoRowPopoverHtml(item)).show();
				positionPopover(e, $pop);
				return;
			}

			var isNonWbsEntry = (item.gubun === "일보" || item.gubun === "프로젝트");
			var issNo = item.issNo || item.workRptNo;
			var coCd = item.coCd || (typeof jwt !== "undefined" && jwt ? jwt.coCd : "") || "GUN";
			if (isNonWbsEntry || !issNo || typeof postAjax !== "function") {
				currentHoverKey = null;
				$pop.html(buildIssueRowPopoverHtml(item, null, false)).show();
				positionPopover(e, $pop);
				return;
			}

			var cacheKey = coCd + "_" + issNo;
			currentHoverKey = cacheKey;
			var cached = progressCache[cacheKey];
			if (cached && (Date.now() - cached.ts) < 30000) {
				$pop.html(buildIssueRowPopoverHtml(item, cached.data, false)).show();
				positionPopover(e, $pop);
				return;
			}

			$pop.html(buildIssueRowPopoverHtml(item, null, true)).show();
			positionPopover(e, $pop);

			postAjax("/user/cm/cm10/selectOrdrgIssueProgressDetail", {
				coCd: coCd,
				issNo: issNo
			}, null, function(data) {
				var detail = (data && data.result) ? data.result : null;
				if (detail) {
					progressCache[cacheKey] = { ts: Date.now(), data: detail };
				}
				if ($pop.is(":visible") && currentHoverKey === cacheKey) {
					$pop.html(buildIssueRowPopoverHtml(item, detail, false));
					if (lastMouseEvent) positionPopover(lastMouseEvent, $pop);
				}
			}, false);
		}

		$(document).off(ns);
		$(window).off(ns);

		$(document).on("mouseenter" + ns, rowSelector, function(e) {
			showPopover(e, $(this).attr("data-ax5grid-tr-data-index"));
		});
		$(document).on("mousemove" + ns, rowSelector, function(e) {
			lastMouseEvent = e;
			positionPopover(e, $("#" + popoverId));
		});
		$(document).on("mouseleave" + ns, rowSelector, hidePopover);
		$(document).on("mouseleave" + ns, gridSelector, hidePopover);
		$(document).on("wheel" + ns + " mousewheel" + ns, gridSelector, hidePopover);
		$(window).on("scroll" + ns + " resize" + ns, hidePopover);
	};
})(window, jQuery);
