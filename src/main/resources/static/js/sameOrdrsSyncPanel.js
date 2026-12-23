/**
 * 동일 수주(ORDRS_NO) 내 타 설비(SALES_CD) 동시처리 우측 패널 공용 모듈
 * 사용 화면: WB2101P01(과제), WB2201P01(일정·TASK)
 * 화면별 차이(조회 URL/파라미터, 컬럼, 체크가능 판정, 배지, 요약)는 옵션·콜백으로 주입한다.
 *
 * SameOrdrsSyncPanel.create({
 *   rootSelector, panelSelector, gridSelector, titleSelector, bodySelector, toggleBtnSelector,
 *   checkboxClass, disabledRowClass, columns(체크박스 제외), checkboxTitle(item, avail),
 *   isSelectable(item), selectedMap(salesCd 키 체크상태 객체),
 *   url, buildParam()(null 반환 시 조회 생략), emptyWhenNoParam, pruneUnselectable,
 *   getModalTarget(), getOrigModalWidth(), calcModalWidth(origW, winW), calcSideGridHeight(winH),
 *   getRepaintGrids(), resizeNamespace, onAfterSetData(list), onCheckChange(item, isChecked, dindex)
 *
 * 선택 옵션 (미지정 시 기본값 = WB2101P01/WB2201P01 현행 동작)
 *   layout(true)             : false 이면 패널 표시/숨김·모달 폭·패널 높이·접기 레이아웃 처리 생략
 *   onResize()               : 지정 시 창 리사이즈(150ms 디바운스) 때 기본 레이아웃 대신 호출
 *   applyCheckedState(true)  : false 이면 조회 시 selectedMap 기반 체크 재적용 생략
 *   onBeforeSetData(list)    : 그리드 반영 직전 목록 가공
 *   manualCheckState(false)  : true 이면 체크 변경 시 syncChecked/selectedMap 갱신을 onCheckChange 에 위임
 *   checkboxWidth(38), escapeCheckboxTitle(true), blockProc(false)
 * })
 */
(function (window, $) {
	"use strict";

	function escapeHtml(text) {
		if (text === null || text === undefined) return "";
		return String(text)
			.replace(/&/g, "&amp;")
			.replace(/</g, "&lt;")
			.replace(/>/g, "&gt;")
			.replace(/"/g, "&quot;")
			.replace(/'/g, "&#039;");
	}

	function ensureSyncLogStyles() {
		if (document.getElementById("sameOrdrsSyncLogStyle")) return;
		var css = [
			".sync-log-wrap { text-align: left !important; }",
			".sync-log-wrap .sync-log-latest { text-align: left !important; }",
			".sync-log-wrap .sync-log-detail { text-align: left !important; }",
			".sync-log-wrap .sync-log-cnt-group { margin-left: auto; display: inline-flex; align-items: center; gap: 4px; }",
			".sync-log-wrap .sync-log-cnt-ok { padding: 1px 6px; border-radius: 9px; background: #dcfce7; color: #15803d; font-size: 10.5px; font-weight: 700; }",
			".sync-log-wrap .sync-log-cnt-miss { padding: 1px 6px; border-radius: 9px; background: #fee2e2; color: #b91c1c; font-size: 10.5px; font-weight: 700; }",
			".sync-log-wrap .sync-log-sec { margin-top: 5px; padding-top: 5px; border-top: 1px dashed #e2e8f0; text-align: left; }",
			".sync-log-wrap .sync-log-sec.sec-ok { margin-top: 3px; padding-top: 4px; border-top: 1px solid #eff6ff; }",
			".sync-log-wrap .sync-log-sec-lbl { display: block; font-size: 10.5px; font-weight: 700; margin-bottom: 3px; }",
			".sync-log-wrap .sync-log-sec-lbl.ok { color: #15803d; }",
			".sync-log-wrap .sync-log-sec-lbl.miss { color: #b91c1c; }",
			".sync-log-wrap .sync-log-sec-all { margin-top: 4px; font-size: 10.5px; color: #15803d; font-weight: 600; }",
			".sync-log-wrap .sync-log-pills { display: flex; flex-wrap: wrap; gap: 3px; align-items: center; }",
			".sync-log-wrap .sync-log-pill { display: inline-flex; align-items: center; gap: 3px; padding: 1px 6px; border-radius: 3px; font-size: 10.5px; font-weight: 600; line-height: 1.4; }",
			".sync-log-wrap .sync-log-pill.main { background: #dbeafe; color: #1e40af; border: 1px solid #93c5fd; }",
			".sync-log-wrap .sync-log-pill.ok { background: #dcfce7; color: #166534; border: 1px solid #86efac; }",
			".sync-log-wrap .sync-log-pill.warn { background: #fef3c7; color: #92400e; border: 1px solid #fcd34d; }",
			".sync-log-wrap .sync-log-pill.skip { background: #f1f5f9; color: #475569; border: 1px solid #cbd5e1; }",
			".sync-log-wrap .sync-log-pill .sync-log-rsn { font-size: 9.5px; font-weight: 500; opacity: 0.85; }",
			".sync-log-wrap .sync-log-hist { text-align: left !important; }",
			"tr.plan-except-locked-row td, td.plan-except-locked-row { background-color: #f1f5f9 !important; color: #94a3b8 !important; cursor: not-allowed !important; }",
			"tr.plan-except-locked-row [data-ax5grid-cellholder], td.plan-except-locked-row [data-ax5grid-cellholder] { color: #94a3b8 !important; }",
			".add_btn_small a.sync-btn-multi { line-height: 13px !important; padding-top: 1px !important; padding-bottom: 1px !important; box-sizing: border-box; vertical-align: middle; }",
			".sync-btn-cnt { display: block; font-size: 10px; line-height: 12px; font-weight: 700; color: #1d4ed8; }"
		].join("\n");
		var style = document.createElement("style");
		style.id = "sameOrdrsSyncLogStyle";
		style.type = "text/css";
		style.appendChild(document.createTextNode(css));
		(document.head || document.getElementsByTagName("head")[0]).appendChild(style);
	}

	function create(opts) {
		var panel = {
			target: null,
			selectedMap: opts.selectedMap || {},
			collapsed: false,
			appliedModalWidth: null,
			syncLogs: []
		};

		panel.isSelectable = function (item) {
			return !!opts.isSelectable(item);
		};

		panel.getList = function () {
			return (panel.target && Array.isArray(panel.target.list)) ? panel.target.list : [];
		};

		panel.getCheckedSalesCds = function (filterFn) {
			var result = [];
			$.each(panel.getList(), function (idx, item) {
				if (!panel.isSelectable(item) || !item.syncChecked) return;
				if (filterFn && !filterFn(item)) return;
				result.push(item.salesCd);
			});
			return result;
		};

		panel.setChecked = function (item, checked) {
			item.syncChecked = checked;
			if (checked) panel.selectedMap[item.salesCd] = true;
			else delete panel.selectedMap[item.salesCd];
		};

		panel.init = function () {
			var columns = [{
				key: "syncChecked",
				label: "선택",
				align: "center",
				width: opts.checkboxWidth || 38,
				formatter: function () {
					var avail = panel.isSelectable(this.item);
					var checkedAttr = (avail && this.item.syncChecked) ? " checked" : "";
					var disabledAttr = avail ? "" : " disabled";
					var titleMsg = opts.checkboxTitle ? opts.checkboxTitle(this.item, avail) : "";
					return '<input type="checkbox" class="' + opts.checkboxClass + '" data-dindex="' + this.dindex + '" title="' + (opts.escapeCheckboxTitle === false ? titleMsg : escapeHtml(titleMsg)) + '"' + checkedAttr + disabledAttr + '>';
				}
			}].concat(opts.columns || []);

			panel.target = new ax5.ui.grid();
			panel.target.setConfig({
				showRowSelector: false,
				multipleSelect: false,
				sortable: false,
				target: $(opts.gridSelector),
				header: {
					align: "center",
					selector: false
				},
				body: {
					columnHeight: 26,
					trStyleClass: function () {
						return !panel.isSelectable(this.item) ? opts.disabledRowClass : "";
					}
				},
				page: {
					display: false
				},
				columns: columns
			});
			panel.bindEvents();
			panel.renderSyncLog();
			return panel;
		};
		panel.initView = panel.init;

		panel.bindEvents = function () {
			$(opts.panelSelector).off("change.sameOrdrsSync").on("change.sameOrdrsSync", "." + opts.checkboxClass, function () {
				var dindex = parseInt($(this).attr("data-dindex"), 10);
				var list = panel.getList();
				if (isNaN(dindex) || !list[dindex]) return;
				if (!panel.isSelectable(list[dindex])) {
					$(this).prop("checked", false);
					return;
				}
				var isChecked = $(this).is(":checked");
				if (!opts.manualCheckState) panel.setChecked(list[dindex], isChecked);
				if (opts.onCheckChange) opts.onCheckChange(list[dindex], isChecked, dindex);
			});

			if (opts.logContainerSelector) {
				$(opts.panelSelector).off("click.sameOrdrsSyncLogClear").on("click.sameOrdrsSyncLogClear", ".sync-log-clear-btn", function (e) {
					e.preventDefault();
					panel.clearSyncLog();
				});
				panel.renderSyncLog();
			}

			var ns = "resize." + opts.resizeNamespace;
			var resizeTimer = null;
			$(window).off(ns).on(ns, function () {
				if ($(opts.rootSelector).length === 0) {
					$(window).off(ns);
					return;
				}
				clearTimeout(resizeTimer);
				resizeTimer = setTimeout(function () {
					if (opts.onResize) {
						opts.onResize();
					} else if ($(opts.panelSelector).is(":visible")) {
						panel.updateLayout(true, true);
					}
				}, 150);
			});
		};

		// sync === true 이면 동기 조회
		panel.setData = function (sync) {
			if (!panel.target) return;
			var targetObj = panel.target;
			var applyList = function (list) {
				if (opts.applyCheckedState !== false) {
					$.each(list, function (idx, item) {
						var selectable = panel.isSelectable(item);
						item.syncChecked = !!(selectable && panel.selectedMap[item.salesCd]);
						if (opts.pruneUnselectable && !selectable && panel.selectedMap[item.salesCd]) {
							delete panel.selectedMap[item.salesCd];
						}
					});
				}
				if (opts.onBeforeSetData) opts.onBeforeSetData(list);
				if (opts.layout !== false) {
					var $panel = $(opts.panelSelector);
					var wasVisible = $panel.is(":visible");
					if (list.length > 0) {
						if (!wasVisible) {
							$panel.show();
							panel.updateLayout(true, true);
						} else {
							panel.updateLayout(true, false);
						}
					} else if (wasVisible) {
						$panel.hide();
						panel.updateLayout(false, true);
					}
				}
				targetObj.setData({
					list: list,
					page: {
						totalElements: list.length
					}
				});
				if (opts.onAfterSetData) opts.onAfterSetData(list);
			};
			var param = opts.buildParam();
			if (!param) {
				if (opts.emptyWhenNoParam) applyList([]);
				return;
			}
			var cb = function (data) {
				applyList((data && data.resultList) ? data.resultList : []);
			};
			if (sync === true) {
				postAjaxSync(opts.url, param, null, cb);
			} else {
				postAjax(opts.url, param, null, cb, opts.blockProc === true);
			}
		};

		panel.updateLayout = function (hasRows, forceRepaintMain) {
			if (opts.layout === false) return;
			if ($(opts.rootSelector).length === 0) return;
			var winW = window.innerWidth || $(window).width() || 1440;
			var winH = window.innerHeight || $(window).height() || 900;
			var widthChanged = false;
			var modalTarget = opts.getModalTarget ? opts.getModalTarget() : null;
			var origW = opts.getOrigModalWidth();

			if (modalTarget && typeof modalTarget.css === "function") {
				var desiredW = origW;
				if (hasRows && !panel.collapsed) {
					desiredW = opts.calcModalWidth(origW, winW);
				}
				if (panel.appliedModalWidth !== desiredW) {
					panel.appliedModalWidth = desiredW;
					modalTarget.css({ width: desiredW });
					widthChanged = true;
				}
			}

			if (hasRows && !panel.collapsed) {
				var sideGridH = opts.calcSideGridHeight(winH);
				var $sideGrid = $(opts.gridSelector);
				if (Math.abs(($sideGrid.height() || 0) - sideGridH) > 2) {
					$sideGrid.height(sideGridH);
					if (panel.target) panel.target.setHeight(sideGridH);
				}
			}

			// 모달 폭 변경 또는 패널 토글/창 리사이즈 시에만 align + repaint (일반 행 클릭 시 더블클릭 이벤트 유실 방지)
			if (widthChanged || forceRepaintMain) {
				setTimeout(function () {
					var grids = (opts.getRepaintGrids ? opts.getRepaintGrids() : []).concat([panel]);
					$.each(grids, function (idx, gv) {
						if (gv && gv.target) {
							if (typeof gv.target.align === "function") gv.target.align();
							if (typeof gv.target.repaint === "function") gv.target.repaint();
						}
					});
				}, 40);
			}
		};

		panel.toggleCollapse = function () {
			if (opts.layout === false) return;
			panel.collapsed = !panel.collapsed;
			var $panel = $(opts.panelSelector);
			if (panel.collapsed) {
				$panel.addClass("collapsed");
				$(opts.titleSelector).hide();
				$(opts.bodySelector).hide();
				$(opts.toggleBtnSelector).text("◀").attr("title", "타 설비 목록 펼치기");
			} else {
				$panel.removeClass("collapsed");
				$(opts.titleSelector).show();
				$(opts.bodySelector).show();
				$(opts.toggleBtnSelector).text("▶").attr("title", "타 설비 목록 접기");
			}
			panel.updateLayout(panel.getList().length > 0, true);
		};

		panel.clearSyncLog = function () {
			panel.syncLogs = [];
			panel.renderSyncLog();
		};

		panel.recordSyncLog = function (entry) {
			if (!entry) return;
			var now = new Date();
			var pad2 = function (n) { return (n < 10 ? "0" : "") + n; };
			var timeStr = pad2(now.getHours()) + ":" + pad2(now.getMinutes()) + ":" + pad2(now.getSeconds());
			var mainSalesCd = entry.mainSalesCd || "";
			var includeMain = entry.includeMain !== false;
			var syncedList = Array.isArray(entry.synced) ? entry.synced.slice() : [];
			var exclList = Array.isArray(entry.excluded) ? entry.excluded.slice() : [];
			var exclItems = Array.isArray(entry.excludedItems) ? entry.excludedItems.slice() : [];
			var exclReason = entry.excludedReason || "상태 제외";

			var syncedSet = {};
			$.each(syncedList, function (i, sc) { syncedSet[sc] = true; });
			var exclReasonMap = {};
			$.each(exclList, function (i, sc) {
				if (sc && !exclReasonMap[sc]) exclReasonMap[sc] = exclReason;
			});
			$.each(exclItems, function (i, it) {
				if (it && it.salesCd) exclReasonMap[it.salesCd] = it.reason || exclReason;
			});

			// 반영되지 않은 동일 수주 내 나머지 타 설비 전수 수집 (제외/미선택/선택불가 사유 구분)
			var notApplied = [];
			if (!includeMain && mainSalesCd) {
				notApplied.push({ salesCd: mainSalesCd, reason: "주 설비 기확정", type: "warn" });
			}
			$.each(panel.getList(), function (idx, item) {
				if (!item || !item.salesCd) return;
				var sc = item.salesCd;
				if (syncedSet[sc]) return;
				if (exclReasonMap[sc]) {
					notApplied.push({ salesCd: sc, reason: exclReasonMap[sc], type: "warn" });
					return;
				}
				var reason = "미선택";
				if (!panel.isSelectable(item)) {
					if (item.sjExistYn !== undefined && item.sjExistYn !== "Y") reason = "과제 미등록";
					else if (item.sjEndYn === "Y" || item.endYn === "Y") reason = "마감";
					else if (item.evlCloseYn === "Y") reason = "평가완료";
					else if (item.sjCloseYn !== undefined && item.sjCloseYn !== "Y") reason = "과제 미확정";
					else if (item.planCloseYn === "Y") reason = "일정 기확정";
					else if (item.planCloseYn === "NONE") reason = "일정 미등록";
					else if (item.l1StagePlanYn !== undefined && item.l1StagePlanYn !== "Y") reason = "단계 일정없음";
					else reason = "선택불가";
				}
				notApplied.push({ salesCd: sc, reason: reason, type: "skip" });
			});
			$.each(exclReasonMap, function (sc, rsn) {
				if (syncedSet[sc]) return;
				var exists = false;
				for (var k = 0; k < notApplied.length; k++) {
					if (notApplied[k].salesCd === sc) { exists = true; break; }
				}
				if (!exists) notApplied.push({ salesCd: sc, reason: rsn, type: "warn" });
			});

			panel.syncLogs.unshift({
				time: timeStr,
				action: entry.action || "수정",
				stage: entry.stage || "",
				detail: entry.detail || "",
				mainSalesCd: mainSalesCd,
				includeMain: includeMain,
				synced: syncedList,
				excluded: exclList,
				excludedReason: exclReason,
				notApplied: notApplied
			});
			if (panel.syncLogs.length > 8) {
				panel.syncLogs.length = 8;
			}
			panel.renderSyncLog();
		};

		panel.renderSyncLog = function () {
			if (!opts.logContainerSelector) return;
			ensureSyncLogStyles();
			var $box = $(opts.logContainerSelector);
			if ($box.length === 0) return;
			$box.addClass("sync-log-wrap");
			if (panel.syncLogs.length === 0) {
				$box.html(
					'<div class="sync-log-hdr"><span class="sync-log-title">▣ 마지막 수정 내역</span></div>' +
					'<div class="sync-log-empty">저장·확정·Ver.Up 처리 시 반영된 설비와 미반영 설비가 구분되어 표시됩니다.</div>'
				);
				return;
			}
			var latest = panel.syncLogs[0];
			var totalApplied = (latest.includeMain && latest.mainSalesCd ? 1 : 0) + latest.synced.length;
			var notApplied = Array.isArray(latest.notApplied) ? latest.notApplied : [];
			var html = '';
			html += '<div class="sync-log-hdr">';
			html += '  <span class="sync-log-title">▣ 마지막 수정 내역</span>';
			html += '  <a href="javascript:void(0);" class="sync-log-clear-btn">지우기</a>';
			html += '</div>';
			html += '<div class="sync-log-latest">';
			html += '  <div class="sync-log-meta">';
			html += '    <span class="sync-log-time">' + escapeHtml(latest.time) + '</span>';
			html += '    <span class="sync-log-action">' + escapeHtml(latest.action) + '</span>';
			if (latest.stage) {
				html += '    <span class="sync-log-stage">[' + escapeHtml(latest.stage) + ']</span>';
			}
			html += '    <span class="sync-log-cnt-group">';
			html += '      <span class="sync-log-cnt-ok">반영 ' + totalApplied + '건</span>';
			if (notApplied.length > 0) {
				html += '      <span class="sync-log-cnt-miss">미반영 ' + notApplied.length + '건</span>';
			}
			html += '    </span>';
			html += '  </div>';
			if (latest.detail) {
				html += '  <div class="sync-log-detail">' + escapeHtml(latest.detail) + '</div>';
			}
			html += '  <div class="sync-log-sec sec-ok">';
			html += '    <span class="sync-log-sec-lbl ok">✓ 반영된 설비 (' + totalApplied + '건)</span>';
			html += '    <div class="sync-log-pills">';
			if (latest.includeMain && latest.mainSalesCd) {
				html += '<span class="sync-log-pill main" title="현재 주 설비 반영 완료">주: ' + escapeHtml(latest.mainSalesCd) + '</span>';
			}
			$.each(latest.synced, function (idx, sc) {
				html += '<span class="sync-log-pill ok" title="동시 반영 완료">✓ ' + escapeHtml(sc) + '</span>';
			});
			html += '    </div>';
			html += '  </div>';
			if (notApplied.length > 0) {
				html += '  <div class="sync-log-sec sec-miss">';
				html += '    <span class="sync-log-sec-lbl miss">✕ 미반영 설비 (' + notApplied.length + '건)</span>';
				html += '    <div class="sync-log-pills">';
				$.each(notApplied, function (idx, item) {
					var pillCls = (item.type === "warn") ? "warn" : "skip";
					var titleTxt = item.salesCd + " (" + item.reason + ")";
					html += '<span class="sync-log-pill ' + pillCls + '" title="' + escapeHtml(titleTxt) + '">'
						+ escapeHtml(item.salesCd)
						+ '<span class="sync-log-rsn">·' + escapeHtml(item.reason) + '</span>'
						+ '</span>';
				});
				html += '    </div>';
				html += '  </div>';
			} else {
				html += '  <div class="sync-log-sec-all">✓ 미반영 설비 없음 (동일 수주 전체 반영)</div>';
			}
			html += '</div>';

			if (panel.syncLogs.length > 1) {
				html += '<div class="sync-log-hist">';
				for (var i = 1; i < panel.syncLogs.length; i++) {
					var h = panel.syncLogs[i];
					var hTotal = (h.includeMain && h.mainSalesCd ? 1 : 0) + h.synced.length;
					var hMiss = Array.isArray(h.notApplied) ? h.notApplied.length : 0;
					var hList = [];
					if (h.includeMain && h.mainSalesCd) hList.push(h.mainSalesCd);
					hList = hList.concat(h.synced);
					var hMissList = (h.notApplied || []).map(function (x) { return x.salesCd + "(" + x.reason + ")"; });
					var hTitle = "반영: " + hList.join(", ") + (hMissList.length > 0 ? (" / 미반영: " + hMissList.join(", ")) : "");
					html += '<div class="sync-log-hist-row" title="' + escapeHtml(hTitle) + '">';
					html += '  <span class="sync-log-time">' + escapeHtml(h.time) + '</span> ';
					html += '  <b>' + escapeHtml(h.action) + '</b>';
					if (h.stage) html += ' [' + escapeHtml(h.stage) + ']';
					html += ' · 반영 ' + hTotal + (hMiss > 0 ? (' / 미반영 ' + hMiss) : '') + ' (' + escapeHtml(hList.join(", ")) + ')';
					html += '</div>';
				}
				html += '</div>';
			}
			$box.html(html);
		};

		return panel;
	}

	function parseJsonArray(val) {
		if (Array.isArray(val)) return val;
		if (!val || typeof val !== "string") return [];
		try {
			var parsed = JSON.parse(val);
			return Array.isArray(parsed) ? parsed : [];
		} catch (e) {
			return [];
		}
	}

	function formatSjBadge(item, prefix, titleText) {
		var p = prefix || "sj";
		var sjExist = item && ((item.sjExistYn !== undefined) ? (item.sjExistYn === "Y") : !!item.sjVerNo);
		var nm = "미확정";
		var cls = p + "-badge-unconf";
		if (!sjExist) {
			nm = "과제없음";
			cls = p + "-badge-block";
		} else if (item.sjEndYn === "Y") {
			nm = "마감";
			cls = p + "-badge-block";
		} else if (item.evlCloseYn === "Y") {
			nm = "평가완료";
			cls = p + "-badge-block";
		} else if (item.sjCloseYn === "Y") {
			nm = "확정";
			cls = p + "-badge-conf";
		}
		var verSuffix = (sjExist && item.sjVerNo) ? (" v" + escapeHtml(item.sjVerNo)) : "";
		var titleAttr = titleText ? (' title="' + escapeHtml(titleText) + '"') : "";
		return '<span class="' + p + '-sync-badge ' + cls + '"' + titleAttr + '>' + nm + verSuffix + '</span>';
	}

	function formatPlanBadge(item, prefix) {
		var p = prefix || "sj";
		var v = (item && item.planCloseYn) ? item.planCloseYn : "NONE";
		var nm = v === "Y" ? "확정" : (v === "N" ? "미확정" : "미수립");
		var cls = v === "Y" ? (p + "-badge-conf") : (v === "N" ? (p + "-badge-unconf") : (p + "-badge-none"));
		if (item && item.planStatusCd === "STAGE_NO_PLAN") {
			nm = "일정없음";
			cls = p + "-badge-block";
		}
		var verSuffix = (v !== "NONE" && item && item.planVerNo) ? (" v" + escapeHtml(item.planVerNo)) : "";
		return '<span class="' + p + '-sync-badge ' + cls + '">' + nm + verSuffix + '</span>';
	}

	// 변경사유(CHG_REASON) 동시 저장 대상 여부: 1레벨 일정이 수립된 설비(확정 'Y' / 미확정 'N' 모두 허용, 미수립 'NONE' 제외)
	function isPlanChangesEligible(item) {
		return !!(item && (item.planCloseYn === "Y" || item.planCloseYn === "N"));
	}

	// 일정예외사항(planExcept)에 따른 그리드 입력 통제 대상 단계 판정
	// - PLANEXCEPT01(예외사항없음): 통제 없음
	// - PLANEXCEPT02(배송으로 작업종료(설치없음)): 출고(11)·도착(12)은 허용, 설치시운전(13, 14)만 차단
	// - 그 외 일정예외사항: 출고(11)·도착(12)·설치시운전(13, 14) 행 입력 차단
	var PLAN_EXCEPT_EXCLUDED_CODES = ["WBSCODE11", "WBSCODE12", "WBSCODE13", "WBSCODE14"];
	var PLAN_EXCEPT02_EXCLUDED_CODES = ["WBSCODE13", "WBSCODE14"];

	function getPlanExceptExcludedCodes(planExcept) {
		var ex = (planExcept || "").trim();
		if (!ex || ex === "PLANEXCEPT01") return [];
		if (ex === "PLANEXCEPT02") return PLAN_EXCEPT02_EXCLUDED_CODES;
		return PLAN_EXCEPT_EXCLUDED_CODES;
	}

	function isPlanExceptLockedCode(planExcept, wbsPlanCodeId) {
		var excluded = getPlanExceptExcludedCodes(planExcept);
		if (!excluded.length) return false;
		return excluded.indexOf(String(wbsPlanCodeId || "")) !== -1;
	}

	// 일정예외사항 잠금 전 제외 대상 단계별 문제(TB_WB24M02) 등록 여부 조회
	function fetchPlanExceptIssueStageMap(coCd, salesCd, planExcept) {
		var issueMap = {};
		if (!coCd || !salesCd || typeof postAjaxSync !== "function") {
			return issueMap;
		}
		var targetCodes = (planExcept !== undefined && planExcept !== null && String(planExcept).trim() !== "")
			? getPlanExceptExcludedCodes(planExcept)
			: PLAN_EXCEPT_EXCLUDED_CODES;
		for (var i = 0; i < targetCodes.length; i++) {
			var codeId = targetCodes[i];
			postAjaxSync("/user/wb/wb22/selectWBS2Level", {
				coCd: coCd,
				salesCd: salesCd,
				wbsPlanCodeKind: codeId
			}, null, function(data) {
				var list = (data && Array.isArray(data.fileList)) ? data.fileList : [];
				var issueCnt = 0;
				var issueTaskNames = [];
				for (var j = 0; j < list.length; j++) {
					var t = list[j];
					var pCnt = Number(t.pIssCnt || 0);
					var rCnt = Number(t.rIssCnt || 0);
					if (pCnt > 0 || rCnt > 0) {
						issueCnt += (pCnt + rCnt);
						if (t.wbsPlanCodeNm) {
							issueTaskNames.push(t.wbsPlanCodeNm);
						}
					}
				}
				if (issueCnt > 0) {
					issueMap[codeId] = {
						issueCnt: issueCnt,
						issueTaskNames: issueTaskNames,
						totalTaskCnt: list.length
					};
				}
			});
		}
		return issueMap;
	}

	function formatPlanExceptIssueAlert(skippedStages) {
		if (!skippedStages || !skippedStages.length) return "";
		return "아래 단계의 세부 TASK에 문제가 등록되어 있어 일정/담당자 초기화(clear) 및 삭제 대상에서 제외되었습니다.\n- "
			+ skippedStages.join("\n- ");
	}

	// 버튼 라벨 아래에 실제 동시 적용 대상 수 "(+N)" 줄바꿈 표기 (WB2101P01 / WB2201P01 공용)
	function applySyncBtnCounts($scope, btnCounts) {
		if (!$scope || !$scope.length || !btnCounts) return;
		ensureSyncLogStyles();
		$.each(btnCounts, function (sel, cnt) {
			var $btn = $scope.find(sel);
			if ($btn.length === 0) return;
			var base = $btn.data("syncBaseLabel") || $btn.data("wb21BaseLabel");
			if (!base) {
				base = $btn.text().replace(/\s*\(\+\d+(?:설비)?\)$/, "").trim();
				$btn.data("syncBaseLabel", base);
			}
			if (cnt > 0) {
				$btn.addClass("sync-btn-multi").html(escapeHtml(base) + '<span class="sync-btn-cnt">(+' + cnt + ')</span>');
			} else {
				$btn.removeClass("sync-btn-multi").text(base);
			}
		});
	}

	// 2레벨 TASK 조작 버튼 영역(#addrow2) 표시 가능 여부 공용 판정
	// 일정 확정(wbsPlanCloseYn='Y' && row.closeYn='Y') + 미마감/미평가완료/이력아님 + 일정예외 미잠금 + 담당자 또는 권한자
	function canManageTaskActions(opts) {
		if (!opts) return false;
		var row = opts.row;
		if (!row) return false;
		if (opts.endYn === "Y" || opts.evlClosed || opts.histYn === "Y") return false;
		if (opts.wbsPlanCloseYn !== "Y" || row.closeYn !== "Y") return false;
		if (isPlanExceptLockedCode(opts.planExcept, row.wbsPlanCodeId)) return false;

		var userId = opts.userId || "";
		if (userId && row.wbsPlanMngId == userId) return true;

		var authInfo = String(opts.authInfo || "");
		if (authInfo.indexOf("AUTH999") !== -1) return true;
		if (userId === "js.nam" || userId === "ssj") return true;
		if (opts.smrizeId && opts.smrizeId == userId) return true;

		var prdIds = String(opts.specrts01 || "").replace(/\s/g, "").split(",").filter(Boolean);
		if (prdIds.indexOf(userId) !== -1) return true;
		var salesIds = String(opts.specrts13 || "").replace(/\s/g, "").split(",").filter(Boolean);
		if (salesIds.indexOf(userId) !== -1) return true;
		return false;
	}

	window.SameOrdrsSyncPanel = {
		create: create,
		escapeHtml: escapeHtml,
		parseJsonArray: parseJsonArray,
		formatSjBadge: formatSjBadge,
		formatPlanBadge: formatPlanBadge,
		isPlanChangesEligible: isPlanChangesEligible,
		PLAN_EXCEPT_EXCLUDED_CODES: PLAN_EXCEPT_EXCLUDED_CODES,
		getPlanExceptExcludedCodes: getPlanExceptExcludedCodes,
		isPlanExceptLockedCode: isPlanExceptLockedCode,
		fetchPlanExceptIssueStageMap: fetchPlanExceptIssueStageMap,
		formatPlanExceptIssueAlert: formatPlanExceptIssueAlert,
		applySyncBtnCounts: applySyncBtnCounts,
		canManageTaskActions: canManageTaskActions
	};
})(window, jQuery);
