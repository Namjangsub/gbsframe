/**
 * ETO 프로세스 맵(CM1003M01, CM1006M01 등) 전용 팝업 권한 연계 헬퍼
 * - ETO 맵 화면은 authArr 미등록 대시보드 성격이므로, 맵 내부에서 열리는 모든 팝업/중첩 팝업이
 *   실제 대상 업무 메뉴(WB2401M01, QM0101M01, PM0101M01 등)의 authArr 권한으로 검증되도록 연계한다.
 * - 권한 우회가 아니라 실제 authArr[0][targetMenuId] 검증을 수행하며, 미보유 시 리다이렉트 대신 안내 후 차단한다.
 * - 공용 global.js / fileTree.js는 수정하지 않고 ETO 맵 페이지에서만 로드한다.
 */
(function (window) {
	if (window.__etoModalAuthInstalled) return;
	window.__etoModalAuthInstalled = true;

	var CMN_MODAL_MENU_MAP = {
		"ordrsIssueList": "WB2401M01"
	};

	function getAuthMap() {
		try {
			var raw = localStorage.getItem("authArr");
			var arr = raw ? JSON.parse(raw) : null;
			return (arr && arr[0]) ? arr[0] : null;
		} catch (e) {
			return null;
		}
	}

	function getCurrentPageMenuId() {
		var path = window.location.pathname || "";
		var slash = path.lastIndexOf("/");
		var dot = path.lastIndexOf(".");
		return (slash >= 0 && dot > slash) ? path.substring(slash + 1, dot) : "";
	}

	function isCurrentPageRegisteredInAuth() {
		var authMap = getAuthMap();
		var curr = getCurrentPageMenuId();
		return !!(authMap && curr && authMap[curr] !== undefined);
	}

	function getNearestStackMenuId() {
		if (typeof modalStack === "undefined" || !modalStack || !Array.isArray(modalStack.modalArr)) {
			return undefined;
		}
		for (var i = modalStack.modalArr.length - 1; i >= 0; i--) {
			var p = modalStack.modalArr[i] && modalStack.modalArr[i].paramObj;
			if (!p) continue;
			var candidate = p.authMenuId || p.parentMenuId;
			if (candidate) return candidate;
		}
		return undefined;
	}

	function resolveMenuIdFromUrl(url, paramObj) {
		var authMap = getAuthMap();
		if (paramObj) {
			if (paramObj.authMenuId) return paramObj.authMenuId;
			if (paramObj.parentMenuId) return paramObj.parentMenuId;
			if (paramObj.pgmId && authMap && authMap[paramObj.pgmId] !== undefined) {
				return paramObj.pgmId;
			}
		}

		var cleanUrl = String(url || "").split("?")[0].split("#")[0];
		var slash = cleanUrl.lastIndexOf("/");
		var dot = cleanUrl.lastIndexOf(".");
		var fileName = (slash >= 0 && dot > slash) ? cleanUrl.substring(slash + 1, dot) : "";
		if (!fileName) return getNearestStackMenuId();

		// 공통 모달 매핑 (ordrsIssueList 등)
		if (CMN_MODAL_MENU_MAP[fileName]) {
			return CMN_MODAL_MENU_MAP[fileName];
		}

		// ERP 팝업 파일명 규격: 예) WB2401P01 -> WB2401M01, CR1002P01 -> CR1001M01
		var m = fileName.match(/^([A-Z]{2}\d{2})(\d{2})P\d+$/i);
		if (m) {
			var exactMenu = (m[1] + m[2] + "M01").toUpperCase();
			if (authMap && authMap[exactMenu] !== undefined) return exactMenu;

			var baseMenu = (m[1] + "01M01").toUpperCase();
			if (authMap && authMap[baseMenu] !== undefined) return baseMenu;

			// 같은 4자리 모듈 prefix 중 사용자에게 권한이 있는 첫 *M* 메뉴 탐색
			if (authMap) {
				var modPrefix = m[1].toUpperCase();
				var keys = Object.keys(authMap);
				for (var k = 0; k < keys.length; k++) {
					if (keys[k].indexOf(modPrefix) === 0 && /M\d+$/i.test(keys[k])) {
						return keys[k];
					}
				}
			}
			return exactMenu;
		}

		// 그 외 공통 검색 모달(userSearch, clntSearch 등)은 상위 모달 메뉴ID 계승
		return getNearestStackMenuId();
	}

	function wrapModalOpener(fnName) {
		var orig = window[fnName];
		if (typeof orig !== "function") return;

		window[fnName] = function (url, width, height, title, paramObj, callback) {
			if (!isCurrentPageRegisteredInAuth()) {
				var pObj = (paramObj && typeof paramObj === "object") ? paramObj : {};
				var targetMenuId = resolveMenuIdFromUrl(url, pObj);
				if (targetMenuId) {
					var authMap = getAuthMap();
					if (!authMap || authMap[targetMenuId] === undefined) {
						alert("[" + targetMenuId + "] 화면 조회 권한이 없습니다.");
						return;
					}
					pObj.authMenuId = targetMenuId;
					pObj.parentMenuId = targetMenuId;
					if (pObj.pgmId && authMap[pObj.pgmId] === undefined) {
						pObj.pgmId = targetMenuId;
					}
					paramObj = pObj;
				}
			}
			return orig.call(this, url, width, height, title, paramObj, callback);
		};
	}

	// ETO 맵 내부에서 열리는 모든 1~4차 모달 래핑
	wrapModalOpener("openModal");
	wrapModalOpener("openSecondModal");
	wrapModalOpener("openThirdModal");
	wrapModalOpener("openFourthModal");
	wrapModalOpener("openAutoModal");

	// 인자 없는 authChk() 호출 시 현재 활성 모달의 실제 메뉴ID로 위임
	if (typeof window.authChk === "function") {
		var origAuthChk = window.authChk;
		window.authChk = function (menuUrl) {
			if (!menuUrl && !isCurrentPageRegisteredInAuth()) {
				var resolved = getNearestStackMenuId();
				if (resolved) {
					var authMap = getAuthMap();
					if (!authMap || authMap[resolved] === undefined) {
						alert("[" + resolved + "] 화면 조회 권한이 없습니다.");
						return false;
					}
					return origAuthChk.call(this, resolved);
				}
			}
			return origAuthChk.call(this, menuUrl);
		};
	}
})(window);
