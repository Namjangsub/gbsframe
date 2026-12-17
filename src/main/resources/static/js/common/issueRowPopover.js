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

	function resolveUnifiedIssueStatus(src) {
		var issSts = String(src.issSts || "").trim();
		var reqNo = String(src.reqNo || "").trim();
		var reqSt = String(src.reqSt || "").trim();
		var sameTimeResult = String(src.sameTimeResult || "").trim();
		var rsltYn = String(src.rsltYn || "").trim();
		var rsltNo = String(src.rsltNo || "").trim();
		var hasReqNo = Boolean(reqNo);
		var hasReqResult = Boolean(sameTimeResult === "Y" || rsltYn === "Y" || rsltNo);
		var hasActDirect = Boolean(
			src.actIssNo ||
			(src.actCnts && String(src.actCnts).trim()) ||
			(src.actApprSts && src.actApprSts !== "미상신")
		);

		var steps = [];
		var activeKey = "";
		var badgeLabel = "";
		var badgeColor = "#2563eb";
		var isRejected = false;

		if (hasReqNo) {
			steps = [
				{ key: "RECV", label: "문제접수", color: "#d9534f" },
				{ key: "REQ",  label: "발주요청 진행", color: "#2e8b57" },
				{ key: "RSLT", label: "발주요청결과 진행", color: "#0d9488" },
				{ key: "DONE", label: "발주요청결과 완료", color: "#2563eb" }
			];
			var targetAppr = (sameTimeResult === "Y") ? (src.reqApprSts || "") : (src.rsltApprSts || "");
			if (reqSt === "REQST03" || issSts === "REQST03") {
				activeKey = "DONE";
				badgeLabel = "발주요청결과 완료";
				badgeColor = "#2563eb";
			} else if (hasReqResult) {
				activeKey = "RSLT";
				if (targetAppr === "반려" || src.reqApprSts === "반려") {
					isRejected = true;
					badgeLabel = (sameTimeResult === "Y") ? "발주요청결과 반려(일괄)" : "발주요청결과 반려";
					badgeColor = "#c62828";
				} else {
					badgeLabel = (sameTimeResult === "Y") ? "발주요청결과 진행중(일괄)" : "발주요청결과 진행중";
					badgeColor = "#0d9488";
				}
			} else {
				activeKey = "REQ";
				if (src.reqApprSts === "반려") {
					isRejected = true;
					badgeLabel = "발주요청 반려";
					badgeColor = "#c62828";
				} else {
					badgeLabel = "요인별 발주요청 진행중";
					badgeColor = "#2e8b57";
				}
			}
		} else {
			steps = [
				{ key: "RECV", label: "접수", color: "#d9534f" },
				{ key: "PROC", label: "문제처리 진행", color: "#f0ad4e" },
				{ key: "DONE", label: "문제조치 완료", color: "#2563eb" }
			];
			if (issSts === "ISSSTS03") {
				activeKey = "DONE";
				badgeLabel = "문제조치 완료";
				badgeColor = "#2563eb";
			} else if (issSts === "ISSSTS02" || issSts === "ISSSTS04" || hasActDirect) {
				activeKey = "PROC";
				if (src.actApprSts === "반려" || src.issApprSts === "반려") {
					isRejected = true;
					badgeLabel = "문제처리 반려";
					badgeColor = "#c62828";
				} else {
					badgeLabel = "문제처리 진행중";
					badgeColor = "#f0ad4e";
				}
			} else {
				activeKey = "RECV";
				if (src.issApprSts === "반려") {
					isRejected = true;
					badgeLabel = "문제접수 반려";
					badgeColor = "#c62828";
				} else {
					badgeLabel = "접수";
					badgeColor = "#d9534f";
				}
			}
		}

		var activeIdx = 0;
		for (var i = 0; i < steps.length; i++) {
			if (steps[i].key === activeKey) {
				activeIdx = i;
				break;
			}
		}

		return {
			hasReqNo: hasReqNo,
			hasReqResult: hasReqResult,
			hasActDirect: hasActDirect,
			steps: steps,
			activeKey: activeKey,
			activeIdx: activeIdx,
			badgeLabel: badgeLabel,
			badgeColor: badgeColor,
			isRejected: isRejected
		};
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
		var stInfo = resolveUnifiedIssueStatus(src);
		var steps = stInfo.steps;
		var activeIdx = stInfo.activeIdx;

		var out = '<div class="popover-stage-flow">';
		for (var i = 0; i < steps.length; i++) {
			var st = steps[i];
			var stateText = "";
			var pillBg = "";
			var pillColor = "";
			var pillBorder = "";
			var activeCls = "";
			var boxBorder = "";

			if (i < activeIdx) {
				stateText = "✓ 완료";
				pillBg = "#e2e8f0";
				pillColor = "#475569";
				pillBorder = "#cbd5e1";
			} else if (i === activeIdx) {
				activeCls = " is-active";
				var curColor = stInfo.isRejected ? "#c62828" : st.color;
				stateText = stInfo.isRejected ? "반려" : (st.key === "DONE" ? "● 완료" : "● 진행중");
				pillBg = curColor;
				pillColor = "#ffffff";
				pillBorder = curColor;
				boxBorder = "border-color:" + curColor + ";";
			} else {
				stateText = "대기";
				pillBg = "#f8fafc";
				pillColor = "#94a3b8";
				pillBorder = "#e2e8f0";
			}

			out += '<div class="popover-stage-step' + activeCls + '" style="' + boxBorder + '">'
			     + '  <div class="popover-stage-label">' + escapeHtml(st.label) + '</div>'
			     + '  <span class="popover-stage-state" style="background:' + pillBg + '; color:' + pillColor + '; border:1px solid ' + pillBorder + ';">'
			     +      escapeHtml(stateText)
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
		var unifiedSt = resolveUnifiedIssueStatus(item);
		var actCause = item.measRst || item.rsltMeasRst;
		var actResult = item.actCnts || item.rsltActCnts;

		var html = "";

		if (hasResult) {
			if (hasReqNo) {
				var reqBadgeColor = unifiedSt.badgeColor;
				var reqBadgeLabel = unifiedSt.badgeLabel;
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
				// if (item.actMh || item.reqAmt) {
				if (item.actHr || item.actDay || item.reqAmt) {
					html += '<div class="popover-divider"></div>';
					var costMh = [];
					// if (item.actMh) costMh.push("공수: " + escapeHtml(item.actMh) + " M/H");
					if (item.actHr) costMh.push("투입시간: " + escapeHtml(item.actHr) + " 시간");
					if (item.actDay) costMh.push("소요일수: " + escapeHtml(item.actDay) + " 일");
					if (item.reqAmt) costMh.push("비용: " + Number(item.reqAmt).toLocaleString() + "원");
					html += '<div class="popover-item"><b>투입실적:</b> ' + costMh.join(" / ") + '</div>';
				}
			} else {
				var actBadgeColor = unifiedSt.badgeColor;
				var actBadgeLabel = unifiedSt.badgeLabel;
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
				// if (item.actMh) {
				// 	html += '<div class="popover-divider"></div>';
				// 	html += '<div class="popover-item"><b>투입공수:</b> ' + escapeHtml(item.actMh) + ' M/H</div>';
				// }
				if (item.actHr || item.actDay) {
					html += '<div class="popover-divider"></div>';
					var hrDay = [];
					if (item.actHr) hrDay.push("투입시간: " + escapeHtml(item.actHr) + " 시간");
					if (item.actDay) hrDay.push("소요일수: " + escapeHtml(item.actDay) + " 일");
					html += '<div class="popover-item"><b>투입실적:</b> ' + hrDay.join(" / ") + '</div>';
				}
			}
		} else if (hasReqNo) {
			var reqBadgeColor2 = unifiedSt.badgeColor;
			var reqBadgeText = unifiedSt.badgeLabel;
			html += '<div class="popover-title" style="color: ' + reqBadgeColor2 + '; border-bottom: 2px solid ' + reqBadgeColor2 + ';">'
			      + '  <span><i class="fas fa-file-invoice" style="margin-right: 5px;"></i>'
			      +    escapeHtml(titleText || reqBadgeText) + '</span>'
			      + '  <span class="popover-badge" style="background: ' + reqBadgeColor2 + ';">' + escapeHtml(reqBadgeText) + '</span>'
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
			var badgeBg = unifiedSt.badgeColor;
			var badgeText = unifiedSt.badgeLabel;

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

	function resolveAmDocStatusText(docStatus, docStatusNm) {
		var code = $.trim(docStatus || "").toUpperCase();
		var map = {
			"DRAFT": "임시저장",
			"TEMP": "임시저장",
			"REQUEST": "상신",
			"PROGRESS": "진행중",
			"POST_PROGRESS": "후결진행",
			"COMPLETED": "최종완료",
			"COMPLETE": "최종완료",
			"REJECTED": "반려",
			"REJECT": "반려",
			"CANCEL": "취소",
			"CANCELLED": "취소",
			"CANCELED": "취소"
		};
		if (map[code]) return map[code];
		if (docStatusNm && /[가-힣]/.test(docStatusNm)) return docStatusNm;
		return docStatusNm || "";
	}

	function evalAmLineCardInfo(line, hasRejected) {
		var lt = $.trim(line.lineType || "").toUpperCase() || "APPR";
		if (lt === "REFERENCE") lt = "REF";
		if (lt === "APPROVE") lt = "APPR";

		var roleMap = {
			"DRAFT": { text: "기안", cls: "is-role-ref", isSeq: true },
			"APPR": { text: "결재", cls: "is-role-appr", isSeq: true },
			"AGREE": { text: "합의", cls: "is-role-agree", isSeq: true },
			"COOP": { text: "협조", cls: "is-role-coop", isSeq: true },
			"POST": { text: "후결", cls: "is-role-post", isSeq: true },
			"REF": { text: "참조", cls: "is-role-ref", isSeq: false },
			"NOTIFY": { text: "통보", cls: "is-role-ref", isSeq: false }
		};
		var role = roleMap[lt] || { text: "결재", cls: "is-role-appr", isSeq: true };
		var st = $.trim(line.lineStatus || "READY").toUpperCase();
		var isRef = (lt === "REF" || lt === "NOTIFY");
		var isCoop = (lt === "COOP");

		var state;
		var isActive = false;
		var isFinished = false;
		if (st === "REJECTED") {
			state = { kind: "reject", text: "반려" };
			isActive = true;
			isFinished = true;
		} else if (st === "APPROVED") {
			state = { kind: "done", text: isRef ? "확인" : (isCoop ? "의견" : "승인") };
			isFinished = true;
		} else if (st === "ARBIT") {
			state = { kind: "done", text: "전결" };
			isFinished = true;
		} else if (st === "PENDING") {
			state = { kind: "progress", text: isRef ? "미확인" : (isCoop ? "협조중" : "진행중") };
			isActive = !hasRejected;
		} else if (st === "POST") {
			state = { kind: "draft", text: "후결대기" };
		} else if (st === "CANCELLED") {
			state = { kind: "none", text: "취소" };
		} else if (hasRejected) {
			state = { kind: "none", text: "중단" };
		} else if (isRef) {
			state = { kind: "none", text: "미확인" };
		} else if (isCoop) {
			state = { kind: "draft", text: "협조대기" };
		} else {
			state = { kind: "draft", text: "대기" };
		}

		var subParts = [];
		if (line.levelNm && String(line.levelNm).trim()) subParts.push(String(line.levelNm).trim());
		if (line.delegateYn === "Y" && line.actualUserNm) subParts.push(String(line.actualUserNm).trim() + " 대결");

		return {
			userId: line.approverId || "",
			userNm: line.approverNm || line.approverId || "-",
			seqPrefix: (role.isSeq && line.lineSeq) ? (line.lineSeq + ". ") : "",
			subText: subParts.join(" · "),
			cfDtRaw: line.apprDt ? String(line.apprDt).trim() : "",
			roleText: role.text,
			roleCls: role.cls,
			isSeq: role.isSeq,
			state: state,
			isActive: isActive,
			isFinished: isFinished
		};
	}

	function evalLegacyLineCardInfo(line, hasRejected) {
		var isShare = (line.todoDiv1CodeId === "TODODIV10" || line.todoDiv1CodeNm === "공유");
		var lt = $.trim(line.lineType || "").toUpperCase() || "APPR";
		if (lt === "REFERENCE") lt = "REF";
		var isRejectedLine = (line.apprRejectYn === "Y" || line.sanctnSttusNm === "반려");
		var isApproved = (line.sanctnSttus === "Y" && !isRejectedLine);

		var roleText = isShare ? "공유" : "결재";
		var roleCls = isShare ? "is-role-share" : "is-role-appr";
		if (!isShare && lt === "AGREE") roleText = "결재·합의";
		else if (!isShare && lt === "COOP") roleText = "결재·협조";

		var state;
		var isActive = false;
		if (isRejectedLine) {
			state = { kind: "reject", text: "반려" };
			isActive = true;
		} else if (isApproved) {
			state = { kind: "done", text: isShare ? "확인" : "승인" };
		} else if (isShare) {
			state = { kind: "draft", text: "미확인" };
		} else if (hasRejected) {
			state = { kind: "none", text: "중단" };
		} else {
			var pre = line.preSttus ? String(line.preSttus).trim() : "";
			if (!pre || pre === "Y") {
				state = { kind: "progress", text: "진행중" };
				isActive = true;
			} else {
				state = { kind: "draft", text: "대기" };
			}
		}

		var subText = (line.jik && String(line.jik).trim()) ? String(line.jik).trim() : "";

		return {
			userId: line.todoId || "",
			userNm: line.todoNm || line.todoId || "-",
			seqPrefix: (!isShare && line.sanctnSn) ? (line.sanctnSn + ". ") : "",
			subText: subText,
			cfDtRaw: line.todoCfDt ? String(line.todoCfDt).trim() : "",
			roleText: roleText,
			roleCls: roleCls,
			isSeq: !isShare,
			state: state,
			isActive: isActive,
			isFinished: (isApproved || isRejectedLine)
		};
	}

	function buildTodoApprovalFlowHtml(item, progressData, isLoading) {
		if (!item || item.todoDiv2CodeId === "TODODIV9999") return "";

		if (isLoading && !progressData) {
			return '<div class="popover-stage-flow" style="justify-content:center; color:#64748b; font-size:10.5px;">'
			     + '  <i class="fa fa-spinner fa-spin" style="margin-right:5px;"></i>결재자 진행현황 확인 중...'
			     + '</div>';
		}

		var lines = $.isArray(progressData) ? progressData : (progressData && $.isArray(progressData.lineList) ? progressData.lineList : []);
		if (!lines || !lines.length) return "";

		var isAm = Boolean(progressData && progressData.amAppliedYn === "Y");
		var sorted = lines.map(function(row, idx) {
			return { row: row, idx: idx };
		}).sort(function(a, b) {
			if (isAm) {
				var seqDiff = (Number(a.row.lineSeq) || 0) - (Number(b.row.lineSeq) || 0);
				return seqDiff !== 0 ? seqDiff : (a.idx - b.idx);
			}
			var divDiff = (a.row.todoDiv1CodeId === "TODODIV20" ? 0 : 1) - (b.row.todoDiv1CodeId === "TODODIV20" ? 0 : 1);
			if (divDiff !== 0) return divDiff;
			var snDiff = (Number(a.row.sanctnSn) || 0) - (Number(b.row.sanctnSn) || 0);
			return snDiff !== 0 ? snDiff : (a.idx - b.idx);
		});

		var hasRejected = false;
		for (var r = 0; r < sorted.length; r++) {
			var rRow = sorted[r].row;
			if (isAm) {
				if ($.trim(rRow.lineStatus || "").toUpperCase() === "REJECTED") {
					hasRejected = true;
					break;
				}
			} else if (rRow.apprRejectYn === "Y" || rRow.sanctnSttusNm === "반려") {
				hasRejected = true;
				break;
			}
		}

		var cardInfos = [];
		for (var k = 0; k < sorted.length; k++) {
			cardInfos.push(isAm
				? evalAmLineCardInfo(sorted[k].row, hasRejected)
				: evalLegacyLineCardInfo(sorted[k].row, hasRejected));
		}

		var myUserId = item.todoId || (typeof jwt !== "undefined" && jwt ? jwt.userId : "") || "";

		var sysPillHtml = isAm
			? '<span class="popover-sys-pill is-am">AM 전자결재</span>'
			: '<span class="popover-sys-pill is-legacy">기존 결재 (AM 미적용)</span>';
		var metaParts = [];
		if (isAm) {
			if (progressData.docNo) metaParts.push(progressData.docNo);
			var docStText = resolveAmDocStatusText(progressData.docStatus, progressData.docStatusNm);
			if (docStText) metaParts.push(docStText);
		} else {
			metaParts.push("결재 / 공유 구분");
		}

		var out = '<div class="popover-appr-wrap">'
		        + '  <div class="popover-appr-meta">'
		        +      sysPillHtml
		        + '    <span class="popover-appr-docinfo">' + escapeHtml(metaParts.join(" · ")) + '</span>'
		        + '  </div>'
		        + '  <div class="popover-stage-flow popover-appr-flow">';

		for (var i = 0; i < cardInfos.length; i++) {
			var info = cardInfos[i];
			var sty = resolveStageBadgeStyle(info.state.kind);
			var isMe = Boolean(myUserId && info.userId && info.userId === myUserId);
			var activeCls = (info.isActive ? " is-active" : "") + (isMe ? " is-me" : "");
			var stepBorder = info.isActive ? ("border-color:" + sty.border + ";") : (isMe ? "border-color:#93c5fd;" : "");

			var cfDtFormatted = (info.isFinished && info.cfDtRaw) ? formatDateStr(info.cfDtRaw) : "";
			if (/^\d{4}-\d{2}-\d{2}$/.test(cfDtFormatted)) {
				cfDtFormatted = cfDtFormatted.slice(5);
			}

			out += '<div class="popover-stage-step' + activeCls + '" style="' + stepBorder + '">'
			     + '  <div><span class="popover-role-pill ' + info.roleCls + '">' + escapeHtml(info.roleText) + '</span></div>'
			     + '  <div class="popover-stage-label">' + escapeHtml(info.seqPrefix + info.userNm) + (isMe ? '<span class="popover-appr-me">나</span>' : '') + '</div>'
			     + (info.subText ? ('  <div class="popover-appr-sub">' + escapeHtml(info.subText) + '</div>') : '')
			     + '  <span class="popover-stage-state" style="background:' + sty.bg + '; color:' + sty.color + '; border:1px solid ' + sty.border + ';">'
			     +      escapeHtml(info.state.text)
			     + '  </span>'
			     + (cfDtFormatted ? ('  <div class="popover-appr-date">' + escapeHtml(cfDtFormatted) + '</div>') : '')
			     + '</div>';

			if (i < cardInfos.length - 1) {
				var nextInfo = cardInfos[i + 1];
				if (info.isSeq && nextInfo.isSeq) {
					out += '<div class="popover-stage-arrow"><i class="fas fa-chevron-right"></i></div>';
				} else if (info.isSeq && !nextInfo.isSeq) {
					out += '<div class="popover-appr-sep"></div>';
				}
			}
		}

		out += '  </div>'
		     + '</div>';
		return out;
	}

	function buildTodoRowPopoverHtml(item, progressData, isLoading) {
		var div1 = item.todoDiv1CodeNm || "";
		var div2 = item.todoDiv2CodeNm || "";
		var isPending = (typeof window.checkSequentialPending === "function") && window.checkSequentialPending(item);

		var themeColor = "#d93025";
		var iconClass = "fa-exclamation-triangle";
		var badgeText = div2 || "문제현황";

		if (div1 === "결재") {
			iconClass = "fa-file-signature";
			if (item.apprRejectYn === "Y") {
				themeColor = "#c62828";
				badgeText = "반려";
			} else if (item.sanctnSttus === "Y") {
				themeColor = "#1a73e8";
				badgeText = "결재완료";
			} else if (isPending) {
				themeColor = "#d9534f";
				badgeText = "이전결재 미결";
			} else {
				themeColor = "#5cb85c";
				badgeText = "즉시결재 가능";
			}
		} else if (div1 === "공유") {
			iconClass = "fa-share-alt";
			if (item.sanctnSttus === "Y") {
				themeColor = "#1a73e8";
				badgeText = "공유확인";
			} else {
				themeColor = "#0275d8";
				badgeText = "공유건";
			}
		}

		var titleHead = (div1 ? ("[" + div1 + "] ") : "") + (div2 || "To-Do");
		var docNo = item.shwTodoNo || item.todoNo;
		var mainText = item.todoDisplayTitl || item.todoTitl;
		var apprFlowHtml = buildTodoApprovalFlowHtml(item, progressData, isLoading);

		var html = "";
		html += '<div class="popover-title" style="color: ' + themeColor + '; border-bottom: 2px solid ' + themeColor + ';">'
		      + '  <span><i class="fas ' + iconClass + '" style="margin-right: 5px;"></i>'
		      +    escapeHtml(titleHead) + '</span>'
		      + '  <span class="popover-badge" style="background: ' + themeColor + ';">' + escapeHtml(badgeText) + '</span>'
		      + '</div>';
		html += apprFlowHtml;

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
		if (item.todoCfDt && String(item.todoCfDt).trim()) {
			html += '<div class="popover-item"><b>처리일자:</b> ' + escapeHtml(formatDateStr(item.todoCfDt)) + '</div>';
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

		function loadCachedPopover(e, $pop, cacheKey, renderFn, url, param, extractFn) {
			currentHoverKey = cacheKey;
			var cached = progressCache[cacheKey];
			if (cached && (Date.now() - cached.ts) < 30000) {
				$pop.html(renderFn(cached.data, false)).show();
				positionPopover(e, $pop);
				return;
			}

			$pop.html(renderFn(null, true)).show();
			positionPopover(e, $pop);

			postAjax(url, param, null, function(data) {
				var resolved = extractFn(data);
				if (resolved !== undefined) {
					progressCache[cacheKey] = { ts: Date.now(), data: resolved };
				}
				if ($pop.is(":visible") && currentHoverKey === cacheKey) {
					$pop.html(renderFn(resolved !== undefined ? resolved : null, false));
					if (lastMouseEvent) positionPopover(lastMouseEvent, $pop);
				}
			}, false);
		}

		function showPopover(e, dindex) {
			if (typeof isGlobalTooltipEnabled === "function" && !isGlobalTooltipEnabled()) {
				hidePopover();
				return;
			}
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
				var todoNo = item.todoNo ? String(item.todoNo).trim() : "";
				var todoKey = item.todoKey ? String(item.todoKey).trim() : "";
				var todoDiv2CodeId = item.todoDiv2CodeId ? String(item.todoDiv2CodeId).trim() : "";
				var todoDiv1CodeId = item.todoDiv1CodeId ? String(item.todoDiv1CodeId).trim() : "";
				var isIssueNoticeRow = (todoDiv2CodeId === "TODODIV9999");
				if (isIssueNoticeRow || !todoNo || !todoDiv2CodeId || typeof postAjax !== "function") {
					currentHoverKey = null;
					$pop.removeClass("is-appr-wide").html(buildTodoRowPopoverHtml(item, null, false)).show();
					positionPopover(e, $pop);
					return;
				}
				var todoCoCd = item.coCd || (typeof jwt !== "undefined" && jwt ? jwt.coCd : "") || "GUN";
				var isCr02Doc = (todoDiv2CodeId === "TODODIV2100" || todoDiv2CodeId === "TODODIV1100");
				var histNo = (isCr02Doc && item.etcField2 !== undefined && item.etcField2 !== null && String(item.etcField2).trim() !== "")
					? String(item.etcField2).trim() : "";
				var todoCacheKey = [todoCoCd, todoDiv1CodeId, todoDiv2CodeId, todoNo, histNo].join("_");
				var reqParam = {
					coCd: todoCoCd,
					todoKey: todoKey,
					todoNo: todoNo,
					todoDiv2CodeId: todoDiv2CodeId
				};
				if (todoDiv1CodeId) reqParam.todoDiv1CodeId = todoDiv1CodeId;
				if (histNo) reqParam.histNo = histNo;

				loadCachedPopover(e, $pop, todoCacheKey, function(progressData, loading) {
					var lineCount = (progressData && $.isArray(progressData.lineList)) ? progressData.lineList.length : 0;
					$pop.toggleClass("is-appr-wide", Boolean(!loading && lineCount >= 5));
					return buildTodoRowPopoverHtml(item, progressData, loading);
				}, "/user/cm/cm10/selectTodoApprovalProgress", reqParam, function(data) {
					return (data && data.result) ? data.result : { amAppliedYn: "N", lineList: [] };
				});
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
			loadCachedPopover(e, $pop, cacheKey, function(detail, loading) {
				return buildIssueRowPopoverHtml(item, detail, loading);
			}, "/user/cm/cm10/selectOrdrgIssueProgressDetail", {
				coCd: coCd,
				issNo: issNo
			}, function(data) {
				return (data && data.result) ? data.result : undefined;
			});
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
