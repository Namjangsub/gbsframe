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

	function formatSignStatus(label, status) {
		if (!status) return null;
		if (status === "Y") return label + ':<span style="color:#1a73e8;font-weight:600;">승인</span>';
		if (status === "N") return label + ':<span style="color:#d93025;font-weight:600;">반려</span>';
		return label + ':<span style="color:#888;">진행</span>';
	}

	function buildIssueRowPopoverHtml(item) {
		var hasReqNo = Boolean(item.reqNo && String(item.reqNo).trim());
		var isNonWbsEntry = (item.gubun === "일보" || item.gubun === "프로젝트");
		var hasResult = Boolean(
			item.issSts === "ISSSTS03" ||
			item.issSts === "REQST03" ||
			(item.actCnts && String(item.actCnts).trim()) ||
			(!isNonWbsEntry && item.acteDt && String(item.acteDt).trim())
		);

		var titleText = item.issueTitle || item.issSj;
		var issueNo = item.workRptNo || item.issNo;
		var occurDt = item.workRptDt || (item.creatDttm ? String(item.creatDttm).slice(0, 10) : "") || item.actsDt || "-";
		var writerNm = item.workRptIdNm || item.creatIdNm;
		var writerText = writerNm ? (writerNm + (item.workRptDeptNm ? " (" + item.workRptDeptNm + ")" : "")) : "";
		var actorText = item.actIdNm ? (item.actIdNm + (item.actDeptNm ? " (" + item.actDeptNm + ")" : "")) : "";
		var typeText = item.subCdNm || item.issDivNm;
		var stageParts = [];
		if (item.gubun) stageParts.push(item.gubun);
		if (item.codeIdNm) stageParts.push(item.codeIdNm);
		var stageText = stageParts.join(" / ");
		var contentText = item.workRptRmk || item.issCnts;

		var html = "";

		if (hasResult) {
			if (hasReqNo) {
				html += '<div class="popover-title" style="color: #1a73e8; border-bottom: 2px solid #1a73e8;">'
				      + '  <span><i class="fas fa-clipboard-check" style="margin-right: 5px;"></i>'
				      +    escapeHtml(titleText || "발주요청 결과") + '</span>'
				      + '  <span class="popover-badge" style="background: #1a73e8;">발주요청 완료</span>'
				      + '</div>';

				if (item.salesCd) {
					html += '<div class="popover-item"><b>Sales Code:</b> ' + escapeHtml(item.salesCd) + '</div>';
				}
				if (stageText) {
					html += '<div class="popover-item"><b>구분/단계:</b> ' + escapeHtml(stageText) + '</div>';
				}
				html += '<div class="popover-item"><b>발주번호:</b> <span style="font-weight:600; color:#1a73e8;">' + escapeHtml(item.reqNo) + '</span></div>';
				html += '<div class="popover-item"><b>완료일자:</b> ' + escapeHtml(item.acteDt || item.reqDt || "-") + '</div>';
				if (actorText) {
					html += '<div class="popover-item"><b>조치담당자:</b> ' + escapeHtml(actorText) + '</div>';
				}
				if (item.vendCdNm) {
					html += '<div class="popover-item"><b>외주업체:</b> ' + escapeHtml(item.vendCdNm) + '</div>';
				}
				if (item.measRst) {
					html += '<div class="popover-divider"></div>';
					html += '<div class="popover-item"><b>조치원인:</b></div>';
					html += '<div class="popover-box" style="border-left-color: #6c757d;">' + escapeHtml(item.measRst) + '</div>';
				}
				if (item.actCnts) {
					html += '<div class="popover-item"><b>조치결과:</b></div>';
					html += '<div class="popover-box" style="border-left-color: #1a73e8; color: #1a73e8; font-weight: 500;">' + escapeHtml(item.actCnts) + '</div>';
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
				html += '<div class="popover-title" style="color: #1a73e8; border-bottom: 2px solid #1a73e8;">'
				      + '  <span><i class="fas fa-check-circle" style="margin-right: 5px;"></i>'
				      +    escapeHtml(titleText || "문제 조치결과") + '</span>'
				      + '  <span class="popover-badge" style="background: #1a73e8;">문제조치 완료</span>'
				      + '</div>';

				if (item.salesCd) {
					html += '<div class="popover-item"><b>Sales Code:</b> ' + escapeHtml(item.salesCd) + '</div>';
				}
				if (stageText) {
					html += '<div class="popover-item"><b>구분/단계:</b> ' + escapeHtml(stageText) + '</div>';
				}
				if (issueNo) {
					html += '<div class="popover-item"><b>문제번호:</b> ' + escapeHtml(issueNo) + '</div>';
				}
				html += '<div class="popover-item"><b>완료일자:</b> ' + escapeHtml(item.acteDt || "-") + '</div>';
				if (writerText) {
					html += '<div class="popover-item"><b>작성자:</b> ' + escapeHtml(writerText) + '</div>';
				}
				if (actorText) {
					html += '<div class="popover-item"><b>조치담당자:</b> ' + escapeHtml(actorText) + '</div>';
				}
				if (item.measRst) {
					html += '<div class="popover-divider"></div>';
					html += '<div class="popover-item"><b>조치원인:</b></div>';
					html += '<div class="popover-box" style="border-left-color: #6c757d;">' + escapeHtml(item.measRst) + '</div>';
				}
				if (item.actCnts) {
					html += '<div class="popover-item"><b>조치결과:</b></div>';
					html += '<div class="popover-box" style="border-left-color: #1a73e8; color: #1a73e8; font-weight: 500;">' + escapeHtml(item.actCnts) + '</div>';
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

			if (item.salesCd) {
				html += '<div class="popover-item"><b>Sales Code:</b> ' + escapeHtml(item.salesCd) + '</div>';
			}
			if (stageText) {
				html += '<div class="popover-item"><b>구분/단계:</b> ' + escapeHtml(stageText) + '</div>';
			}
			html += '<div class="popover-item"><b>발주번호:</b> <span style="font-weight:600; color:#28a745;">' + escapeHtml(item.reqNo) + '</span></div>';

			if (item.reqDt || item.custReqDt) {
				var reqDtStr = item.reqDt || "-";
				if (item.custReqDt) reqDtStr += " (고객요구: " + item.custReqDt + ")";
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
			html += '<div class="popover-item"><b>요청일자:</b> ' + escapeHtml(item.creatDttm) + '</div>';
		}
		if (item.todoNm) {
			html += '<div class="popover-item"><b>대상자:</b> ' + escapeHtml(item.todoNm) + '</div>';
		}
		if (item.dudtIntendDt) {
			html += '<div class="popover-item"><b>납기예정일:</b> ' + escapeHtml(item.dudtIntendDt) + '</div>';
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

		function hidePopover() {
			$("#" + popoverId).hide();
		}

		function showPopover(e, dindex) {
			if (dindex === undefined || dindex === null || dindex === "") return;
			var gv = (typeof getGridView === "function") ? getGridView() : null;
			if (!gv || !gv.target || !gv.target.list) return;
			var item = gv.target.list[dindex];
			if (!item) return;

			var $pop = $("#" + popoverId);
			if ($pop.length === 0) {
				$pop = $('<div id="' + popoverId + '" class="issue-row-popover"></div>');
				$("body").append($pop);
			}
			var html = (mode === 'todo') ? buildTodoRowPopoverHtml(item) : buildIssueRowPopoverHtml(item);
			$pop.html(html).show();
			positionPopover(e, $pop);
		}

		$(document).off(ns);
		$(window).off(ns);

		$(document).on("mouseenter" + ns, rowSelector, function(e) {
			showPopover(e, $(this).attr("data-ax5grid-tr-data-index"));
		});
		$(document).on("mousemove" + ns, rowSelector, function(e) {
			positionPopover(e, $("#" + popoverId));
		});
		$(document).on("mouseleave" + ns, rowSelector, hidePopover);
		$(document).on("mouseleave" + ns, gridSelector, hidePopover);
		$(document).on("wheel" + ns + " mousewheel" + ns, gridSelector, hidePopover);
		$(window).on("scroll" + ns + " resize" + ns, hidePopover);
	};
})(window, jQuery);
