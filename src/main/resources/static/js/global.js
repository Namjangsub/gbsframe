// GNB 메뉴 접힘 상태 사전 적용 (화면 전환 시 좌측 메뉴 및 상단 영역 번쩍임/FOUC 완전 방지)
(function() {
	try {
		if (typeof localStorage !== 'undefined' && localStorage.getItem('GBS:menuCollapsed') === 'Y') {
			var style = document.createElement('style');
			style.id = 'gbs-menu-collapse-prestyle';
			style.textContent =
				'#head_area { display: none !important; } ' +
				'.menu_off { left: 0 !important; } ' +
				'.menu_off .off_btn::before { transform: rotate(270deg) !important; } ' +
				'#top_area { margin-left: 15px !important; width: calc(100% - 15px) !important; } ' +
				'#main_area { margin-left: 15px !important; width: calc(100% - 15px) !important; }';
			(document.head || document.documentElement).appendChild(style);
		}
	} catch (e) {}
})();

var setCookie = function(name, value, exp) {
	var date = new Date();
	date.setTime(date.getTime() + exp * 24 * 60 * 60 * 1000);
	document.cookie = name + '=' + value + ';expires=' + date.toUTCString() + ';path=/';
};

var getCookie = function(name) {
	var value = document.cookie.match('(^|;) ?' + name + '=([^;]*)(;|$)');
	return value? value[2] : null;
};

var deleteCookie = function (name) {
	var temp = getCookie(name);
	if(temp){
		setCookie(name, temp, 0);
	}
}

var DOMAIN_URL = "";
//function isMobile() {
//    return /Android|webOS|iPhone|iPad|iPod|BlackBerry|IEMobile|Opera Mini/i.test(navigator.userAgent);
//}

//const deviceType = isMobile(); //desktop, tablet, phone// ✅ async IIFE로 감싸서 await 사용
var deviceType='';
var ipadType='';
var connErrorUrl = '/static/index.html';
(async () => {
	deviceType = await isMobile();   // 'desktop'
	if (deviceType == "desktop") {
		connErrorUrl = '/static/index.html';
	} else if (deviceType == "phone") {
		connErrorUrl = `/static/mobile/index.html`;
	} else if (deviceType == "tablet") {
		connErrorUrl = `/static/tablet/index.html`;
	} else {
		connErrorUrl = '/static/index.html';
	}
})();

async function isMobile() {
  const ff = await detectFormFactor();
  return ff;
}
async function isMobileType() {
  const ff = await detectFormFactor();
  //  return ff === 'phone' || ff === 'tablet';
//  return (ff =="desktop") ? "" : ff;
  return ff;
}
/**
 * 스마트폰/태블릿/데스크톱 판별 (크로스 브라우저 안전)
 * 우선순위: UA-CH(model/mobile) → UA 모델 패턴 → Viewport(600dp) → 보조 휴리스틱
 */
async function detectFormFactor() {
  ipadType = "";
  // 1) Chromium의 User-Agent Client Hints (고정확) : model/mobile 등 고엔트로피 값
  if (navigator.userAgentData && navigator.userAgentData.getHighEntropyValues) {
    try {
      const { model, mobile, platform, platformVersion } =
        await navigator.userAgentData.getHighEntropyValues(['model','mobile','platform','platformVersion']);
      // 모델 우선(삼성/레노버/화웨이/샤오미/아이패드 등)
	  if (/iPad/i.test(model)) ipadType="iPad";
      if (isTabletModel(model) || /iPad/i.test(model)) return 'tablet';
      if (isPhoneModel(model)) return 'phone';
      // 모바일 플래그: true면 폰/태블릿 중 하나. 아래 뷰포트로 세분화
      if (mobile === false && /Windows|macOS|Chrome OS|Linux/i.test(platform)) return 'desktop';
    } catch (_) {}
  }

  // 2) UA 문자열 패턴 (iOS13+ 아이패드는 Mac처럼 보일 수 있으니 보정)
  const ua = navigator.userAgent || '';
  // iPadOS 13+ 보정: MacIntel + 터치
  const isIPadOS13Up = navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1;
  if (/iPad/i.test(ua) || isIPadOS13Up)
	{
		ipadType = 'iPad';
		return 'tablet';
	}

  if (isTabletModel(ua)) return 'tablet';
  if (isPhoneModel(ua)) return 'phone';
  // 3) 뷰포트 휴리스틱 (Material Design 기준 600dp 이상이면 태블릿)
  const dpr = window.devicePixelRatio || 1;
  const minCssPx = Math.min(window.screen.width, window.screen.height) / dpr; // CSS px ≈ dp
  if (minCssPx >= 600) return 'tablet';

  // 4) 보조 휴리스틱: Android이면서 UA에 Mobile이 없으면 태블릿일 가능성 (약함)
  if (/Android/i.test(ua) && !/Mobile/i.test(ua)) return 'tablet';

  // 5) 모바일 키워드
  if (/Android|webOS|iPhone|iPod|BlackBerry|IEMobile|Opera Mini/i.test(ua)) return 'phone';

  // 데스크톱 후보
  if (/Windows|Macintosh|X11|Linux/i.test(ua)) return 'desktop';

  return 'unknown';
}

// --- 모델 패턴 헬퍼들 ---
function isTabletModel(s) {
  if (!s) return false;
  // 삼성 태블릿: SM-T*, SM-X*
  if (/\bSM-[TX]\w+/i.test(s)) return true;
  // 레노버 태블릿
  if (/\bLenovo TB-\w+/i.test(s)) return true;
  // 화웨이 태블릿
  if (/\b(MediaPad|MatePad)\b/i.test(s)) return true;
  // 샤오미 패드
  if (/\b(Mi ?Pad|Mipad|Pad [0-9])\b/i.test(s)) return true;
  return false;
}
//  /**
//   * 디자인 기준폭 대비 initial-scale 자동 계산 후 meta viewport 설정
//   *
//   * @param {number} designWidth - 화면 설계 기준 가로 해상도(예: 1920, 1600 등)
//   * @param {object} options
//   *   - mode:       'css' | 'physical'  (기본 'css')
//   *   - designHeight: 물리기준일 때 기준 세로 해상도 (예: 1080, 1200 등, 없으면 가로비율로 추정)
//   *   - lockScale: true 이면 maximum-scale를 initial과 같게 고정 (기본 true)
//   *   - scalable:  false 이면 user-scalable=no (줌 금지), true 이면 줌 허용
//   */
// 전역 유틸 객체 (이미 있다면 내부만 취사선택해서 쓰시면 됩니다)
var applyResponsiveViewport = (function () {

  function applyResponsive(designWidth, options) {
    if (!designWidth || designWidth <= 0) return;

    var opts = Object.assign({
      mode: 'css',          // 'css' | 'physical'
      designHeight: null,   // physical 모드일 때 기준 세로 해상도
      lockScale: true,
      scalable: false
    }, options || {});

    // 1) viewport meta 찾기 (없으면 생성)
    var meta = document.querySelector('meta[name="viewport"]');
    if (!meta) {
      meta = document.createElement('meta');
      meta.name = 'viewport';
      document.head.appendChild(meta);
    }

    // 2) 현재 뷰포트 크기(CSS px 기준)
	if (deviceType == "desktop") {
		cssWidth = window.innerWidth  || document.documentElement.clientWidth;
		cssHeight = window.innerHeight || document.documentElement.clientHeight;
	} else {
		var cssWidth  = screen.width  || window.innerWidth;
		var cssHeight = screen.height || window.innerHeight;
	}
    if (!cssWidth || !cssHeight) return;

	// === 단순 CSS 가로폭 기준 ===
	var href = window.location.href || '';
	if (href.indexOf('mobile') !== -1) {
		scale = 1;
	} else {
		scale = cssWidth / designWidth;
	}
    // 3) 너무 커지는 경우 1로 제한 (PC 큰 해상도에서 확대 방지)
    if (scale > 1) {
      scale = 1;
    }

	if (deviceType != 'tablet') scale = scale * 0.95;
	if (ipadType == 'iPad') scale = scale * 0.6;
    // 4) 소수점 정리
//    scale = Math.round(scale * 1000) / 1000;
    scale = Math.floor(scale * 100) / 100;

    // 5) meta content 구성
    var content = 'width=device-width, initial-scale=' + scale;

    if (opts.lockScale) {
      content += ', maximum-scale=' + scale;
    }

//	console.log('innerWidth/innerHeight :', window.innerWidth, window.innerHeight);
//	console.log('visualViewport        :',
//	    window.visualViewport && window.visualViewport.width,
//	    window.visualViewport && window.visualViewport.height);
//	console.log('screen.width/height   :', screen.width, screen.height);
//	console.log('devicePixelRatio      :', window.devicePixelRatio);
//
//	console.log('cssWidth=', cssWidth,
//	            'cssHeight=', cssHeight,
//	            'scaleW=', cssWidth / designWidth,
//	            'scaleH=', cssHeight / opts.designHeight,
//	            'scale(final)=', scale);
//	alert('innerWidth/innerHeight :' + window.innerWidth + ', ' + window.innerHeight
//		+ '\nvisualViewport        :' + (window.visualViewport && window.visualViewport.width)
//		                              + ', ' + (window.visualViewport && window.visualViewport.height)
//		+ '\nscreen.width/height   :'+screen.width + ', ' + screen.height
//		+ '\nscale(final)          :'+ scale
//		+ '\ndevicePixelRatio      :' + window.devicePixelRatio);
    if (opts.scalable === false) {
      content += ', user-scalable=no';
    }

    meta.setAttribute('content', content);
  }

  return {
    applyResponsive: applyResponsive
  };

})();


/**
 * ax5grid용 롱터치(태블릿/모바일 전용)
 *  - gridInstance : new ax5.ui.grid() 인스턴스
 *  - handler(grid, dindex, item, $cell, colKey, evt)
 */
function bindTabletLongPressForGrid(gridInstance, handler) {
    if (!gridInstance) {
//        console.warn("bindTabletLongPressForGrid: gridInstance is null/undefined");
        return;
    }

    // 터치가 없는 환경(PC 브라우저)이면 롱터치 스킵
	var isTouchDevice = ('ontouchstart' in window) || navigator.maxTouchPoints > 0;
	if (!isTouchDevice) {
//	    console.log("bindTabletLongPressForGrid: no real touch device, but keep binding for debug");
		return;
	}

    var $root = gridInstance.$target || $(gridInstance.target);
    if (!$root || $root.length === 0) {
//        console.warn("bindTabletLongPressForGrid: root target not found");
        return;
    }
	//   스크롤영역(body) + 프리징영역(left-body) 둘 다 대상
    var $bodyPanel = 	$root.find(
	        '[data-ax5grid-panel="body"],' +
	        '[data-ax5grid-panel="left-body"]'
	         + ',[data-ax5grid-panel="aside-body"]' //aside-body(행번호)도 추가
	    );
    if ($bodyPanel.length === 0) {
//        console.warn("bindTabletLongPressForGrid: body panel not found");
        return;
    }

//    console.log("bindTabletLongPressForGrid: bind on BODY", $bodyPanel.get(0));

	// 디버그: BODY 까지 터치가 오는지 확인
//	$bodyPanel.on("touchstart.gridLongPressDebug", function(e){
//	    console.log("[DEBUG] body touchstart bubbled, target=", e.target);
//	});

	// 이전 바인딩 제거
    $bodyPanel.off(".gridLongPressTouch");

    var LONG_PRESS_MS  = 600;	// 0.6초 이상 눌러야 롱프레스
    var MOVE_THRESHOLD = 10; 	// 10px 이상 움직이면 취소

    var pressTimer = null;
    var moved      = false;
    var startX     = 0;
    var startY     = 0;

    function clearPressTimer() {
        if (pressTimer !== null) {
            clearTimeout(pressTimer);
            pressTimer = null;
        }
        moved = false;
    }
	//   data-ax5grid-data-index 를 가진 TD 전체에 대해 롱터치 허용
//    var CELL_SELECTOR = 'td[data-ax5grid-panel-name="body-scroll"]';
//	var CELL_SELECTOR = 'td[data-ax5grid-data-index]';
	var CELL_SELECTOR = 'td[data-ax5grid-column-attr="default"]';

	// 변경 : panel-name + column-attr 를 같이 사용
//	var CELL_SELECTOR = 'td[data-ax5grid-column-attr="default"][data-ax5grid-panel-name="body-scroll"]';

	// 기본 롱탭 메뉴(다운로드/공유/인쇄 등) 막기
	// 우클릭/롱탭 메뉴 방지용
	$bodyPanel
	    .css({
	        "-webkit-touch-callout": "none",
	        "-webkit-user-select": "none",
	        "user-select": "none"
	    })
	    .off("contextmenu.gridLongPressTouch")
	    .on("contextmenu.gridLongPressTouch", function (e) {
	        e.preventDefault();
	        return false;
	    });


    // colindex → 컬럼 key 로 매핑하는 헬퍼
    function resolveColKeyFromCell($cell) {
        // 1) 혹시라도 column-key 가 달려 있다면 우선 사용
        var key = $cell.attr("data-ax5grid-column-key");
        if (key) return key;

        // 2) 일반적인 body 셀: colindex 기반
        var colIndex = Number($cell.attr("data-ax5grid-column-colindex"));

        // ax5grid 내부 컬럼 정의에서 찾아오기
        var colGroup = gridInstance.colGroup ||
                       (gridInstance.config && gridInstance.config.columns);

        if (colGroup && colGroup[colIndex]) {
            // 보통 key 필드에 필드명이 들어 있음 (fileName, fileType 등)
            return colGroup[colIndex].key || colGroup[colIndex].field || null;
        }
        return null;
    }

    // touchstart

//	$bodyPanel.on("pointerdown.gridLongPressTouch", CELL_SELECTOR, function (e) {
    $bodyPanel.on("touchstart.gridLongPressTouch", CELL_SELECTOR, function (evt) {
//		console.log("[LONGPRESS] touchstart RAW", evt, this);
        var e = evt.originalEvent || evt;
        if (!e.touches || e.touches.length === 0) return;

        var touch = e.touches[0];
        startX = touch.clientX;
        startY = touch.clientY;
        moved  = false;

        var $cell = $(this);

        var $tr    = $cell.closest("[data-ax5grid-tr-data-index]");
        var dindex = Number($tr.attr("data-ax5grid-tr-data-index"));
        var doindex = Number($tr.attr("data-ax5grid-tr-data-o-index"));

        // 여기서 필드명으로 변환
        var colKey = resolveColKeyFromCell($cell);

//        console.log("[LONGPRESS] touchstart cell", "dindex=", dindex, "doindex=", doindex, "colKey=", colKey  );

        clearPressTimer();

        pressTimer = setTimeout(function () {
            pressTimer = null;
            if (moved) return;

//            var list = gridInstance.getList();
//            var item = list[dindex];
			var item = gridInstance.list[doindex];

//            console.log(">>> [LONGPRESS] FIRED", "dindex=", dindex, "doindex=", doindex, "colKey=", colKey, "item=", item );

            if (typeof handler === "function") {
                handler(gridInstance, dindex, doindex,  item, $cell, colKey, evt);
            }
        }, LONG_PRESS_MS);
    });

    $bodyPanel.on("touchmove.gridLongPressTouch", CELL_SELECTOR, function (evt) {
        if (!pressTimer) return;

        var e = evt.originalEvent || evt;
        if (!e.touches || e.touches.length === 0) return;
        var touch = e.touches[0];

        var dx = Math.abs(touch.clientX - startX);
        var dy = Math.abs(touch.clientY - startY);

        if (dx > MOVE_THRESHOLD || dy > MOVE_THRESHOLD) {
            moved = true;
            clearPressTimer();
        }
    });

    $bodyPanel.on("touchend.gridLongPressTouch touchcancel.gridLongPressTouch",
        CELL_SELECTOR,
        function () {
            clearPressTimer();
        }
    );
}


function isPhoneModel(s) {
  if (!s) return false;
  // 삼성 폰: SM-S*, SM-A*, SM-M*
  if (/\bSM-[SAM]\w+/i.test(s)) return true;
  // 기타 보완 가능
  return false;
}

// --- 선택: 서버와 연계하기 위해 판정값을 쿠키로 넘김 ---
async function setFormFactorCookie() {
  const ff = await detectFormFactor();
  document.cookie = "form_factor=" + ff + ";path=/;max-age=86400;SameSite=Lax";
  return ff;
}

// 예시 사용
setFormFactorCookie().then(ff => {
//  console.log('detected form factor:', ff);
  // ff === 'tablet' 이면 태블릿 전용 레이아웃/그리드 설정 등 분기
});


var authorizationToken = localStorage.getItem("access_token");
var jwt = '';
if (authorizationToken) {
	var jwt = parseJwt(authorizationToken);
} else {
	// 토큰이 없는 경우 처리
//	console.log("Access token not found");
	// redirectToLogin();
}
var menuIdx = getCookie("menuIdx");

if (typeof ax5 !== 'undefined' && typeof ax5.ui !== 'undefined') {
	if (typeof ax5.ui.mask === 'function') {
		var mask = new ax5.ui.mask();
		var secondMask = new ax5.ui.mask();
		var thirdMask = new ax5.ui.mask();
		var fourthMask = new ax5.ui.mask();
	}
	if (typeof ax5.ui.modal === 'function') {
		var modal = new ax5.ui.modal();			//메인모달
		var secondModal = new ax5.ui.modal();	//popup모달
		var thirdModal = new ax5.ui.modal();	//추가1
		var fourthModal = new ax5.ui.modal();	//추가2
		var blindModal = new ax5.ui.modal();
	}
	if (typeof ax5.ui.toast === 'function') {
		var toast = new ax5.ui.toast();
		toast.setConfig({
		    width: 500,
		    displayTime: 5000,
		    icon: '<i class="fa fa-bell"></i>',
		    containerPosition: "top-left",
		    closeIcon: '<i class="fa fa-times"></i>'
		});

		toast.init();
	}
	if (typeof ax5.ui.grid === 'function') {
		// 그리드 총건수 표기 커스텀
//		ax5.ui.grid.tmpl.page_status = function(){return '<span>총 {{totalElements}}건</span>';};
		ax5.ui.grid.tmpl.page_status = function(){
		    return '<span>{{{progress}}} {{fromRowIndex}} - {{toRowIndex}} of {{dataRowCount}} {{#dataRealRowCount}}  현재페이지 {{.}}{{/dataRealRowCount}} {{#totalElements}}  전체갯수 {{.}}{{/totalElements}}</span>';
		  };

		// 그리드 formatter money 커스텀
		ax5.ui.grid.formatter["money"] = function () {
			if (typeof this.value !== "undefined") {
				if(typeof this.value == "number"){
					this.value = String(parseFloat(this.value.toFixed(3)));
				}
			    let val = this.value;
			    let regExpPattern = new RegExp('([0-9])([0-9][0-9][0-9][,.])');
			    let arrNumber = (val || "").split('.');
			    arrNumber[0] += '.';

			    do {
			        arrNumber[0] = arrNumber[0].replace(regExpPattern, '$1,$2');
			    } while (regExpPattern.test(arrNumber[0]));

			    return (arrNumber.length > 1) ? arrNumber[0] + arrNumber[1] : arrNumber[0].split('.')[0];
			}else{
				return "";
			}
	    };

		// "※ 공유 및 결재" 류 레거시 결재 그리드(todoCfOpn + 성명 컬럼)에 Teams 채팅 아이콘 자동 적용
		if (!ax5.ui.grid._gbsTeamsChatPatched) {
			var _OrigAx5Grid = ax5.ui.grid;
			var _patchGridConfig = function (config) {
				try {
					if (config && Array.isArray(config.columns)) {
						var isExcelGrid = config.target && $(config.target).attr('data-ax5grid') === 'excel-grid';
						if (!isExcelGrid) {
							attachTeamsChatToApprovalColumns(config.columns);
						}
					}
				} catch (e) {}
			};
			var _PatchedAx5Grid = function () {
				if (arguments.length > 0 && arguments[0]) {
					_patchGridConfig(arguments[0]);
				}
				var res = _OrigAx5Grid.apply(this, arguments);
				var inst = (res && typeof res === 'object') ? res : this;
				if (inst && typeof inst.setConfig === 'function' && !inst._gbsTeamsChatSetConfigWrapped) {
					var _origSetConfig = inst.setConfig;
					inst._gbsTeamsChatSetConfigWrapped = true;
					inst.setConfig = function (config) {
						_patchGridConfig(config);
						return _origSetConfig.apply(this, arguments);
					};
				}
				return res;
			};
			_PatchedAx5Grid.prototype = _OrigAx5Grid.prototype;
			Object.keys(_OrigAx5Grid).forEach(function (k) {
				_PatchedAx5Grid[k] = _OrigAx5Grid[k];
			});
			_PatchedAx5Grid._gbsTeamsChatPatched = true;
			ax5.ui.grid = _PatchedAx5Grid;
		}
	}

}
var commonModal = {};

// 모달 스택
function ModalStack() {
	this.modalArr = [];
}
ModalStack.prototype.push = function(modalObj){
	this.modalArr.push(modalObj);
}
ModalStack.prototype.pop = function(){
	return this.modalArr.pop() || null;
}
ModalStack.prototype.last = function(){
	return this.modalArr[this.modalArr.length-1];
}
ModalStack.prototype.size = function(){
	return this.modalArr.length;
}
ModalStack.prototype.close = function(){
	this.pop().target.close();
}
var modalStack = new ModalStack();

var ubiprefix = "";

if(jwt){
	switch (jwt.serverType){
    case "prod" :
        ubiprefix = "https://gbs.gunyangitt.co.kr:8443/ubi4";
        break;
    case "dev" :
        ubiprefix = "http://localhost:8090/ubi4";
        break;
    case "local" :
        ubiprefix = window.location.protocol + "//" + window.location.hostname + ":8443/ubi4";
        break;
    default :
        ubiprefix = "https://gbs.gunyangitt.co.kr:8443/ubi4";
	}
}

var openModal = function(url, width, height, title, paramObj, callback) {
	modal.open({
		header: {
			title: title,
	        btns: {
//	            minimize: {
//	                label: '<i class="fa fa-minus-circle" aria-hidden="true"></i>', onClick: function () {
//	                    modal.minimize();
//	                }
//	            },
//	            maximize: {
//	                label: '<i class="fa fa-plus-circle" aria-hidden="true"></i>', onClick: function () {
//	                	modal.css({width:$(window).width(), height: $(window).height()});
//	                	let ax5gridObj = $('[data-ax5grid]');
//	                	$('[data-ax5grid]').each(function() {
//	                		  var ax5gridAttributeValue = $(this).attr('data-ax5grid');
//	                		  console.log('Grid Name:', ax5gridAttributeValue);
//	                	});
//	                }
//	            },
	        	close: {
//	                label: '<i class="fa fa-times-circle" aria-hidden="true"></i>',
	                label: '<img src="/static/img/close.ico" style="width: 20px; height: 20px;" alt="Close Icon">',
	                onClick: function () {
	                	if (typeof setMouseTrackerVisible === 'function') {
	                		setMouseTrackerVisible(false);
	                	}
	                	modalStack.close();
	                }
	            }
	        }
	    },
        width: width,
        height: height,
        closeToEsc: false,
        onStateChanged: function () {
            if (this.state === "open") {
                mask.open();
                var modalObj = {
                	"target": this.self,
                	"paramObj": paramObj,
                	"callback": callback
                }
                modalStack.push(modalObj);
            }
            else if (this.state === "close") {
                mask.close();
            }
        }
    }, function () {
    	var targetEl = this.$["body-frame"];
//    	$.get(url, function(data) {
//    		targetEl.append(data);
//      	});

    	$.ajax({url: url, method: 'GET',
    		  headers: {'Authorization': authorizationToken },
    		  success: function(data) { targetEl.append(data); },
    		  error: function(xhr) {
  	            alert("로그인이 만료되었습니다.");
  	            logoutClick();
//  	            location.href = connErrorUrl;
//    			  console.error("모달 HTML 로딩 실패:", xhr.status, xhr.statusText);
  	            }
    		});
    });
};

var openSecondModal = function(url, width, height, title, paramObj, callback) {
	secondModal.open({
		header: {
			title: title,
			btns: {
	        	close: {
//	                label: '<i class="fa fa-times-circle" aria-hidden="true"></i>',
	                label: '<img src="/static/img/close.ico" style="width: 20px; height: 20px;" alt="Close Icon">',
	                onClick: function () {
	                	if (typeof setMouseTrackerVisible === 'function') {
	                		setMouseTrackerVisible(false);
	                	}
	                	modalStack.close();
	                }
	            }
	        }
	    },
        width: width,
        height: height,
        closeToEsc: false,
        onStateChanged: function () {
        	if (this.state === "open") {
                secondMask.open();
        		var modalObj = {
                	"target": this.self,
                	"paramObj": paramObj,
                	"callback": callback
                }
                modalStack.push(modalObj);
        	} else if (this.state === "close") {
        		secondMask.close();
            }
        }
    }, function () {
    	var targetEl = this.$["body-frame"];
//    	$.get(url, function(data) {
//    		targetEl.append(data);
//      	});

    	$.ajax({url: url, method: 'GET',
    		  headers: {'Authorization': authorizationToken },
    		  success: function(data) { targetEl.append(data); },
    		  error: function(xhr) {
  	            alert("로그인이 만료되었습니다.");
  	            logoutClick();
//  	            location.href = connErrorUrl;
//    			  console.error("모달 HTML 로딩 실패:", xhr.status, xhr.statusText);
  	            }
    		});
    });
};

var openThirdModal = function(url, width, height, title, paramObj, callback) {
	var size = {width, height};
	if (deviceType != 'desktop') {
		// 1) 현재 뷰포트 기준으로 모달 크기 계산(좁으면 거의 풀스크린)
		function resolveModalSize(w, h) {
		  var vw = window.innerWidth || document.documentElement.clientWidth;
		  var vh = window.innerHeight || document.documentElement.clientHeight;

		  var isNarrow = vw <= 900; // 모바일/좁은 폭 기준(필요시 조정)
		  var margin = isNarrow ? 8 : 40;

		  // 숫자(px)만 들어온다고 가정하고 clamp (문자열 '100%' 등은 그대로 사용)
		  function clampSize(v, max) {
		    if (typeof v === "number") return Math.max(320, Math.min(v, max));
		    return v; // '100%' 같은 값은 그대로
		  }

		  if (isNarrow) {
		    // 모바일: 화면에 맞춰 크게 열고, 스크롤은 body-frame에서 처리
		    return {
		      width: vw - margin,
		      height: vh - margin - 36
		    };
		  }
		  // 데스크톱: 원래 주어진 값 유지하되 화면 밖으로 나가지 않게만 clamp
		  return {
		    width: clampSize(w, vw - margin),
		    height: clampSize(h, vh - margin - 36)
		  };
		}

		size = resolveModalSize(width, height);
	}

	thirdModal.open({
		header: {
			title: title,
			btns: {
	        	close: {
//	                label: '<i class="fa fa-times-circle" aria-hidden="true"></i>',
	                label: '<img src="/static/img/close.ico" style="width: 20px; height: 20px;" alt="Close Icon">',
	                onClick: function () {
	                	if (typeof setMouseTrackerVisible === 'function') {
	                		setMouseTrackerVisible(false);
	                	}
	                	modalStack.close();
	                }
	            }
	        }
	    },
        width: size.width,
        height: size.height,
        closeToEsc: false,
        onStateChanged: function () {
        	if (this.state === "open") {
                thirdMask.open();
        		var modalObj = {
                	"target": this.self,
                	"paramObj": paramObj,
                	"callback": callback
                }
                modalStack.push(modalObj);
        	} else if (this.state === "close") {
        		thirdMask.close();
            }
        }
    }, function () {
    	var targetEl = this.$["body-frame"];
//    	$.get(url, function(data) {
//    		targetEl.append(data);
//      	});
		if (deviceType != 'desktop') {
			// 2) ★ 모달 본문에서 스크롤이 생기도록 강제 (핵심)
			//    (body-frame이 실제 스크롤 컨테이너가 됨)
			targetEl.css({
			  "overflow-y": "auto",
			  "overflow-x": "hidden",
			  "-webkit-overflow-scrolling": "touch"
			});

			// 3) fragment를 누적 append 하지 말고, 매번 교체(레이아웃/이벤트 중복 방지)
			targetEl.empty();
		}
    	$.ajax({url: url, method: 'GET',
    		  headers: {'Authorization': authorizationToken },
    		  success: function(data) {
					targetEl.append(data);

					if (deviceType != 'desktop') {
						// 4) 좁은 폭에서 세로배치/스크롤이 확실히 먹게끔 “컨테이너 높이/스크롤” 보조
						//    (fragment 안에 .container가 있으면 적용, 없으면 무시)
						var $container = targetEl.find('.container').first();
						if ($container.length) {
						  // 모달 body-frame 안에서만 동작하도록: height를 100%로 두고 내부는 세로 스택 CSS가 처리
						  $container.css({
						    "max-width": "100%",
						    "box-sizing": "border-box"
						  });
						}
					}
			  },
    		  error: function(xhr) {
  	            alert("로그인이 만료되었습니다.");
  	            logoutClick();
//  	            location.href = connErrorUrl;
//    			  console.error("모달 HTML 로딩 실패:", xhr.status, xhr.statusText);
  	            }
    		});
    });
};

var openFourthModal = function(url, width, height, title, paramObj, callback) {
	fourthModal.open({
		header: {
			title: title,
			btns: {
	        	close: {
//	                label: '<i class="fa fa-times-circle" aria-hidden="true"></i>',
	                label: '<img src="/static/img/close.ico" style="width: 20px; height: 20px;" alt="Close Icon">',
	                onClick: function () {
	                	if (typeof setMouseTrackerVisible === 'function') {
	                		setMouseTrackerVisible(false);
	                	}
	                	modalStack.close();
	                }
	            }
	        }
	    },
        width: width,
        height: height,
        closeToEsc: false,
        onStateChanged: function () {
        	if (this.state === "open") {
                fourthMask.open();
        		var modalObj = {
                	"target": this.self,
                	"paramObj": paramObj,
                	"callback": callback
                }
                modalStack.push(modalObj);
        	} else if (this.state === "close") {
        		fourthMask.close();
            }
        }
    }, function () {
    	var targetEl = this.$["body-frame"];
//    	$.get(url, function(data) {
//    		targetEl.append(data);
//      	});

    	$.ajax({url: url, method: 'GET',
    		  headers: {'Authorization': authorizationToken },
    		  success: function(data) { targetEl.append(data); },
    		  error: function(xhr) {
  	            alert("로그인이 만료되었습니다.");
  	            logoutClick();
//  	            location.href = connErrorUrl;
//    			  console.error("모달 HTML 로딩 실패:", xhr.status, xhr.statusText);
  	            }
    		});
    });
};

// 현재 열린 모달 스택 깊이(modalStack.size())를 감지해 자동으로 "다음 레벨" 모달로 연다.
// 기존 openModal/openSecondModal/openThirdModal/openFourthModal 과 그 호출처(~1,200곳)는 그대로 두어 무영향.
// 화면이 진입 경로에 따라 서로 다른 레벨(1차/3차 등)로 열릴 수 있는 곳에서, 레벨을 하드코딩하지 않고 이 함수를 쓰면 된다.
// 시그니처는 기존 opener 들과 동일: (url, width, height, title, paramObj, callback)
var openAutoModal = function(url, width, height, title, paramObj, callback) {
	var lvl = 0;
	try {
		if (typeof modalStack !== 'undefined' && modalStack && typeof modalStack.size === 'function') {
			lvl = modalStack.size();
		}
	} catch (e) { lvl = 0; }
	if (lvl <= 0)  return openModal(url, width, height, title, paramObj, callback);
	if (lvl === 1) return openSecondModal(url, width, height, title, paramObj, callback);
	if (lvl === 2) return openThirdModal(url, width, height, title, paramObj, callback);
	return openFourthModal(url, width, height, title, paramObj, callback);
};

var openBlindModal = function(url, width, height, title, paramObj, callback) {
	blindModal.open({
		header: {
			title: title,
			btns: {close: {}
            }
	    },
        width: width,
        height: height,
        closeToEsc: false,
        onStateChanged: function () {
        	if (this.state === "open") {
        		var modalObj = {
                	"target": this.self,
                	"paramObj": paramObj,
                	"callback": callback
                }
                modalStack.push(modalObj);
        	}
        }
    }, function () {
    	var targetEl = this.$["body-frame"];
//    	$.get(url, function(data) {
//    		targetEl.append(data);
//      	});

    	$.ajax({url: url, method: 'GET',
    		  headers: {'Authorization': authorizationToken },
    		  success: function(data) { targetEl.append(data); },
    		  error: function(xhr) {
  	            alert("로그인이 만료되었습니다.");
  	            logoutClick();
//  	            location.href = connErrorUrl;
//    			  console.error("모달 HTML 로딩 실패:", xhr.status, xhr.statusText);
  	            }
    		});
    });
};

function parseJwt(token) {

//	console.log('parseJwt !!!');
	if(token == null) {
		if(location.href.search("/static/index.html") != -1  || location.href.search("/static/mobile/index.html") != -1 || location.href.search("/static/tablet/index.html") != -1 )  {
			return;
		}else{
			location.href = connErrorUrl;
		}
	}
    try {
        var base64Url = token.split('.')[1];
		var base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
		var jsonPayload = decodeURIComponent(atob(base64).split('').map(function(c) {
			return '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2);
		}).join(''));

		return JSON.parse(jsonPayload);
    } catch (e) {
        console.error("JWT Parsing Error:", e);
        return null;
    }
};


function selectGridValidation(obj) {
	if(obj.getList("selected").length > 1) {
		customAlert("한건 만 선택해주세요.");
		return true;
	}
	if(obj.getList("selected").length == 0) {
		customAlert("선택된 데이터가 없습니다.");
		return true;
	}
}

function selectGridValidationM(obj) {
	if(obj.getList("selected").length == 0) {
		customAlert("선택된 데이터가 없습니다.");
		return true;
	}
}

function checkGridRow(grid, type){
	var isValid = true;
	if(grid.getList("selected").length == 0){
		customAlert("선택된 데이터가 없습니다.");
		isValid = false;
	}

	if(type == "single"){
		if(grid.getList("selected").length > 1){
			customAlert("한건 만 선택해주세요.");
			isValid = false;
		}
	}
	return isValid;
}



function setupAuthorization(headerValue) {
	$.ajaxSetup({
		contentType: "application/x-www-form-urlencoded; charset=utf-8",
		beforeSend: function (request)
        {
            request.setRequestHeader("Authorization", headerValue);
        }
	});
}


// refresh_token 요청용 함수
const clientId = "frontend-app";
const clientSecret = "gunyang";
const basicAuth = btoa(`${clientId}:${clientSecret}`);

// 결재 알림톡 발송 실패 경고(서버 jsonView 응답의 notifyWarning). 결재 결과와 별개이므로 콜백(화면 이동 포함) 전에 먼저 알린다.
function notifyApprovalWarning(data) {
	if (data && data.notifyWarning) alert(data.notifyWarning);
}

function postAjax(url, data, contentType, callback, blockProc=true, retryCount = 0) {
	if (typeof $.blockUI === 'function' && blockProc) openProgress(true);
	if(contentType == null) {
		contentType = "application/json; charset=utf-8";
		data = JSON.stringify(data);
	} else if(contentType == "form") {
		contentType = "application/x-www-form-urlencoded; charset=utf-8";
	} else {
		contentType = contentType;
	}
	$.ajax({
	    type: "POST",
	    url: url,
	    contentType: contentType,
	    xhrFields: { withCredentials: true },
	    data: data,
	    beforeSend: function (request) {
            request.setRequestHeader("Authorization", authorizationToken);
        },
	    success: function(data, status, xhr) {
	        let newToken = xhr.getResponseHeader('X-New-Access-Token');
	        if (newToken) {
	        	newToken = "Bearer " + newToken;
	        	localStorage.setItem("access_token", newToken);
	        	authorizationToken = newToken;
	        	jwt = parseJwt(authorizationToken);
	        }
	    	notifyApprovalWarning(data);
	    	callback(data);
	    },
	    error: function (xhr) {
	            if (xhr.status === 401 || xhr.status === 403) {
	                alert("로그인이 만료되었습니다.");
	                logoutClick();
	                location.href = connErrorUrl;
	            }
                console.error("요청 실패:", xhr);
                callback(xhr);
//                return;
	    },
        complete: function() {
        	if (typeof $.blockUI === 'function' && blockProc) openProgress(false);
        }
	});
}


function postAjaxSync(url, data, contentType, callback, retryCount = 0) {

	if(contentType == null) {
		contentType = "application/json; charset=utf-8";
		data = JSON.stringify(data);
	} else if(contentType == "form") {
		contentType = "x-www-form-urlencoded; charset=utf-8";
	}
	$.ajax({
	    type: "POST",
	    url: url,
	    contentType: contentType,
	    xhrFields: { withCredentials: true },
	    data: data,
	    async: false,
	    beforeSend: function (request) {
            request.setRequestHeader("Authorization", authorizationToken);
        },
	    success: function(data, status, xhr) {
	        let newToken = xhr.getResponseHeader('X-New-Access-Token');
	        if (newToken) {
	        	newToken = "Bearer " + newToken;
	        	localStorage.setItem("access_token", newToken);
	        	authorizationToken = newToken;
	        	jwt = parseJwt(authorizationToken);
	        }
	    	notifyApprovalWarning(data);
	    	callback(data);
	    },
	    error: function (xhr) {
	    	if (xhr.status === 401 || xhr.status === 403) {
//                alert("로그인이 만료되었습니다.");
                logoutClick();
                location.href = connErrorUrl;
            }

            console.error("요청 실패:", xhr);
            callback(xhr);
	    },
	});
}

function deleteAjax(url, data, contentType, callback, blockProc=true, retryCount = 0) {
	if (typeof $.blockUI === 'function' && blockProc) openProgress(true);
	if(contentType == null) {
		contentType = "application/json; charset=utf-8";
	}
	$.ajax({
	    type: "DELETE",
	    url: url,
	    contentType: contentType,
	    xhrFields: { withCredentials: true },
	    data: JSON.stringify(data),
	    beforeSend: function (request) {
            request.setRequestHeader("Authorization", authorizationToken);
        },
	    success: function(data, status, xhr) {
	        let newToken = xhr.getResponseHeader('X-New-Access-Token');
	        if (newToken) {
	        	newToken = "Bearer " + newToken;
	        	localStorage.setItem("access_token", newToken);
	        	authorizationToken = newToken;
	        	jwt = parseJwt(authorizationToken);
	        }
	    	notifyApprovalWarning(data);
	    	callback(data);
	    },
	    error: function (xhr) {
	    	if (xhr.status === 401 || xhr.status === 403) {
//              alert("로그인이 만료되었습니다.");
                logoutClick();
                location.href = connErrorUrl;
            }

            console.error("요청 실패:", xhr);
            callback(xhr);
	    },
        complete: function() {
        	if (typeof $.blockUI === 'function' && blockProc) openProgress(false);
        }
	});
}

function putAjax(url, data, contentType, callback, blockProc=true, retryCount = 0) {
	if (typeof $.blockUI === 'function' && blockProc) openProgress(true);
	if(contentType == null) {
		contentType = "application/json; charset=utf-8";
	}
	$.ajax({
	    type: "PUT",
	    url: url,
	    contentType: contentType,
	    xhrFields: { withCredentials: true },
	    data: JSON.stringify(data),
	    beforeSend: function (request) {
            request.setRequestHeader("Authorization", authorizationToken);
        },
	    success: function(data, status, xhr) {
	        let newToken = xhr.getResponseHeader('X-New-Access-Token');
	        if (newToken) {
	        	newToken = "Bearer " + newToken;
	        	localStorage.setItem("access_token", newToken);
	        	authorizationToken = newToken;
	        	jwt = parseJwt(authorizationToken);
	        }
	    	notifyApprovalWarning(data);
	    	callback(data);
	    },
	    error: function (xhr) {
	    	if (xhr.status === 401 || xhr.status === 403) {
//              alert("로그인이 만료되었습니다.");
                logoutClick();
				location.href = connErrorUrl;
            }

            console.error("요청 실패:", xhr);
            callback(xhr);
	    },
        complete: function() {
        	if (typeof $.blockUI === 'function' && blockProc) openProgress(false);
        }
	});
}

var heic2AnyLoader = null;

function loadHeic2AnyForUpload() {
	if (typeof window.heic2any === "function") {
		return Promise.resolve(window.heic2any);
	}
	if (heic2AnyLoader) {
		return heic2AnyLoader;
	}

	heic2AnyLoader = new Promise(function(resolve, reject) {
		var script = document.createElement("script");
		script.src = "/static/js/heic2any.min.js";
		script.onload = function() {
			if (typeof window.heic2any === "function") {
				resolve(window.heic2any);
			} else {
				reject(new Error("heic2any library was loaded but is unavailable."));
			}
		};
		script.onerror = function() {
			reject(new Error("Failed to load heic2any library."));
		};
		document.head.appendChild(script);
	});
	return heic2AnyLoader;
}

function resizeHeicCompanionPng(pngBlob, maxSide, targetBytes) {
	maxSide = maxSide || 1000;
	targetBytes = targetBytes || (950 * 1024);

	return new Promise(function(resolve, reject) {
		var imageUrl = URL.createObjectURL(pngBlob);
		var image = new Image();

		image.onload = function() {
			URL.revokeObjectURL(imageUrl);

			var sourceWidth = image.naturalWidth || image.width;
			var sourceHeight = image.naturalHeight || image.height;
			var sourceLongSide = Math.max(sourceWidth, sourceHeight);
			if (!sourceWidth || !sourceHeight) {
				reject(new Error("Converted PNG has invalid dimensions."));
				return;
			}

			if (sourceLongSide <= maxSide && pngBlob.size <= targetBytes) {
				resolve(pngBlob);
				return;
			}

			var initialScale = Math.min(1, maxSide / sourceLongSide);
			var initialWidth = Math.max(1, Math.round(sourceWidth * initialScale));
			var initialHeight = Math.max(1, Math.round(sourceHeight * initialScale));

			function renderPng(width, height) {
				var canvas = document.createElement("canvas");
				canvas.width = width;
				canvas.height = height;

				var context = canvas.getContext("2d");
				if (!context) {
					reject(new Error("Canvas is unavailable for HEIC resize."));
					return;
				}

				context.fillStyle = "#ffffff";
				context.fillRect(0, 0, width, height);
				context.drawImage(image, 0, 0, width, height);

				canvas.toBlob(function(resizedBlob) {
					if (!resizedBlob || resizedBlob.size === 0) {
						reject(new Error("HEIC companion PNG resize returned an empty result."));
						return;
					}

					var longSide = Math.max(width, height);
					if (resizedBlob.size <= targetBytes || longSide <= 400) {
						resolve(resizedBlob);
						return;
					}

					var estimatedScale = Math.sqrt(targetBytes / resizedBlob.size) * 0.95;
					var nextScale = Math.min(0.9, Math.max(0.7, estimatedScale));
					var nextWidth = Math.max(1, Math.floor(width * nextScale));
					var nextHeight = Math.max(1, Math.floor(height * nextScale));

					if (nextWidth === width && nextHeight === height) {
						resolve(resizedBlob);
						return;
					}
					renderPng(nextWidth, nextHeight);
				}, "image/png");
			}

			renderPng(initialWidth, initialHeight);
		};

		image.onerror = function() {
			URL.revokeObjectURL(imageUrl);
			reject(new Error("Converted PNG could not be loaded for resize."));
		};

		image.src = imageUrl;
	});
}

function prepareHeicCompanionFiles(formData) {
	if (typeof FormData === "undefined" || !(formData instanceof FormData)) {
		return Promise.resolve(formData);
	}
	if (typeof formData.forEach !== "function") {
		return Promise.reject(new Error("This browser does not support HEIC multipart preprocessing."));
	}

	var heicFiles = [];
	var existingPngCounts = {};
	formData.forEach(function(value, fieldName) {
		if (typeof File === "undefined" || !(value instanceof File) || !value.name) {
			return;
		}
		if (fieldName === "heicPngFiles") {
			var existingName = value.name.toLowerCase();
			existingPngCounts[existingName] = (existingPngCounts[existingName] || 0) + 1;
			return;
		}
		if (/\.(heic|heif)$/i.test(value.name)) {
			heicFiles.push(value);
		}
	});

	if (heicFiles.length === 0) {
		return Promise.resolve(formData);
	}

	return loadHeic2AnyForUpload().then(function(convert) {
		var sequence = Promise.resolve();
		heicFiles.forEach(function(heicFile) {
			sequence = sequence.then(function() {
				var pngName = heicFile.name.replace(/\.(heic|heif)$/i, ".png");
				var key = pngName.toLowerCase();
				if (existingPngCounts[key] > 0) {
					existingPngCounts[key]--;
					return;
				}
				return convert({ blob: heicFile, toType: "image/png" }).then(function(result) {
					var pngBlob = Array.isArray(result) ? result[0] : result;
					if (!(pngBlob instanceof Blob) || pngBlob.size === 0) {
						throw new Error("HEIC to PNG conversion returned an empty result: " + heicFile.name);
					}
					// 보고서 출력용 PNG는 긴 변 1000px, 약 950KB 이하로 축소한다.
					return resizeHeicCompanionPng(pngBlob, 1000, 950 * 1024);
				}).then(function(resizedPngBlob) {
					formData.append("heicPngFiles", resizedPngBlob, pngName);
				});
			});
		});
		return sequence.then(function() { return formData; });
	});
}

function handleHeicUploadFailure(error, blockProc) {
	if (typeof $.blockUI === "function" && blockProc) openProgress(false);
	console.error("HEIC conversion failed:", error);
	var message = "HEIC 파일을 PNG로 변환하지 못했습니다. 파일을 확인한 후 다시 시도해 주세요.";
	if (typeof customAlert === "function") {
		customAlert(message);
	} else {
		alert(message);
	}
}

function filePostAjax(url, data, callback, blockProc=true, retryCount = 0) {
	// HEIC 변환이 시작되는 시점부터 화면을 막아 중복 저장 클릭을 방지한다.
	if (typeof $.blockUI === 'function' && blockProc) openProgress(true);
	prepareHeicCompanionFiles(data).then(function(preparedData) {
		_filePostAjaxPrepared(url, preparedData, callback, blockProc, retryCount);
	}).catch(function(error) {
		handleHeicUploadFailure(error, blockProc);
	});
}

function filePostAjaxButton(url, data, callback, blockProc=true, retryCount = 0) {
	if (typeof $.blockUI === 'function' && blockProc) openProgress(true);
	prepareHeicCompanionFiles(data).then(function(preparedData) {
		_filePostAjaxButtonPrepared(url, preparedData, callback, blockProc, retryCount);
	}).catch(function(error) {
		handleHeicUploadFailure(error, blockProc);
	});
}

function filePutAjax(url, data, callback, blockProc=true, retryCount = 0) {
	if (typeof $.blockUI === 'function' && blockProc) openProgress(true);
	prepareHeicCompanionFiles(data).then(function(preparedData) {
		_filePutAjaxPrepared(url, preparedData, callback, blockProc, retryCount);
	}).catch(function(error) {
		handleHeicUploadFailure(error, blockProc);
	});
}

function _filePostAjaxPrepared(url, data, callback, blockProc=true, retryCount = 0) {
	if (typeof $.blockUI === 'function' && blockProc) openProgress(true);
	$.ajax({
//		enctype: 'multipart/form-data',
	    type: "POST",
	    url: url,
	    processData: false,
		contentType: false,
	    xhrFields: { withCredentials: true },
	    data: data,
	    beforeSend: function (request) {
            request.setRequestHeader("Authorization", authorizationToken);
        },
	    success: function(data, status, xhr) {
	        let newToken = xhr.getResponseHeader('X-New-Access-Token');
	        if (newToken) {
	        	newToken = "Bearer " + newToken;
	        	localStorage.setItem("access_token", newToken);
	        	authorizationToken = newToken;
	        	jwt = parseJwt(authorizationToken);
	        }
	    	notifyApprovalWarning(data);
	    	callback(data);
	    },
	    error: function (xhr) {
	    	if (xhr.status === 401 || xhr.status === 403) {
//                alert("로그인이 만료되었습니다.");
                logoutClick();
				location.href = connErrorUrl;
            }

            console.error("요청 실패:", xhr);
            callback(xhr);
	    },
        complete: function() {
        	if (typeof $.blockUI === 'function' && blockProc) openProgress(false);
        }
	});
}

function _filePostAjaxButtonPrepared(url, data, callback, blockProc=true, retryCount = 0) {
	if (typeof $.blockUI === 'function' && blockProc) openProgress(true);

	$.ajax({
//		enctype: 'multipart/form-data',
	    type: "POST",
	    url: url,
	    processData: false,
		contentType: false,
	    xhrFields: { withCredentials: true },
	    data: data,
	    beforeSend: function (request) {
            request.setRequestHeader("Authorization", authorizationToken);
        },
	    success: function(data, status, xhr) {
	        let newToken = xhr.getResponseHeader('X-New-Access-Token');
	        if (newToken) {
	        	newToken = "Bearer " + newToken;
	        	localStorage.setItem("access_token", newToken);
	        	authorizationToken = newToken;
	        	jwt = parseJwt(authorizationToken);
	        }
	    	notifyApprovalWarning(data);
	    	callback(data);
	    },
	    error: function (xhr) {
	    	if (xhr.status === 401 || xhr.status === 403) {
//                alert("로그인이 만료되었습니다.");
                logoutClick();
				location.href = connErrorUrl;
            }

            console.error("요청 실패:", xhr);
            callback(xhr);
	    },
        complete: function() {
			if (typeof $.blockUI === 'function' && blockProc) openProgress(false);
        }
	});
}

function _filePutAjaxPrepared(url, data, callback, blockProc=true, retryCount = 0) {
	if (typeof $.blockUI === 'function' && blockProc) openProgress(true);
	$.ajax({
//		enctype: 'multipart/form-data',
	    type: "PUT",
	    url: url,
	    processData: false,
		contentType: false,
	    xhrFields: { withCredentials: true },
	    data: data,
	    beforeSend: function (request) {
            request.setRequestHeader("Authorization", authorizationToken);
        },
	    success: function(data, status, xhr) {
	        let newToken = xhr.getResponseHeader('X-New-Access-Token');
	        if (newToken) {
	        	newToken = "Bearer " + newToken;
	        	localStorage.setItem("access_token", newToken);
	        	authorizationToken = newToken;
	        	jwt = parseJwt(authorizationToken);
	        }
	    	notifyApprovalWarning(data);
	    	callback(data);
	    },
	    error: function (xhr) {
	    	if (xhr.status === 401 || xhr.status === 403) {
//                alert("로그인이 만료되었습니다.");
                logoutClick();
				location.href = connErrorUrl;
            }

            console.error("요청 실패:", xhr);
            callback(xhr);
	    },
        complete: function() {
        	if (typeof $.blockUI === 'function' && blockProc) openProgress(false);
        }
	});
}


function ubiExportAjax(fileName, arg, callback) {
	var url = ubiprefix + "/ubiexport.jsp";
	url += "?file="+fileName;
	url += "&arg="+encodeURIComponent(arg);
	// Report 서버에 요청 보내기
	$.ajax({
	    url: url,
	    method: "GET",
	    dataType: "html",
	    success: function(result) {
	    	callback(JSON.parse(result));
//	    	callback(result);
	    },
	    error: function(result) {
	    	callback(JSON.parse(result));
	    }
	});
}

function ubiExportAjaxSync(fileName, arg, callback) {
	var url = ubiprefix + "/ubiexport.jsp";
	url += "?file="+fileName;
	url += "&arg="+encodeURIComponent(arg);
	// Report 서버에 요청 보내기
	$.ajax({
		url: url,
		method: "GET",
		dataType: "html",
	    async: false,
		success: function(result) {
			callback(JSON.parse(result));
//	    	callback(result);
		},
		error: function(result) {
			callback(JSON.parse(result));
		}
	});
}


function downloadPDFFromBase64(base64Data, fileName) {
	var byteCharacters = atob(base64Data); // Base64 디코딩
	var byteNumbers = new Array(byteCharacters.length);
	for (var i = 0; i < byteCharacters.length; i++) {
		byteNumbers[i] = byteCharacters.charCodeAt(i);
	}
	var byteArray = new Uint8Array(byteNumbers);
	var file = new Blob([byteArray], { type: 'application/pdf' });

//		// 파일을 form 객체에 추가
//	    var formData = new FormData();
//	    formData.append('file', file, fileName);

	//받은 파일을 다운로드 하는작업임
//	var url = URL.createObjectURL(file);
//	var anchor = $('<a>');
//	anchor.attr('href', url);
//	anchor.attr('download', fileName);
//
//	$('body').append(anchor);
//	anchor[0].click();
//	anchor.remove();
//
//	URL.revokeObjectURL(url);

	return file;
}

function downloadImageFromBase64(base64Data, fileName, fileType , type) {
    var byteCharacters = atob(base64Data); // Base64 디코딩
    var byteNumbers = new Array(byteCharacters.length);

    for (var i = 0; i < byteCharacters.length; i++) {
        byteNumbers[i] = byteCharacters.charCodeAt(i);
    }
    var byteArray = new Uint8Array(byteNumbers);
    var file = "";
    if (type == "image") {
    	file = new Blob([byteArray], { type: 'image/' + fileType , lastModified: Date.now() }); // 이미지 파일로 설정, 필요한 경우 수정 가능
    } else {
        file = new File([blob], fileName,  { type: 'application/octet-stream' , lastModified: new Date()});
    }

	return file;
}



function base64ToFile(base64Data, fileName, fileType , type) {
    const byteCharacters = atob(base64Data);
    const byteArray = new Uint8Array(byteCharacters.length);

    for (let i = 0; i < byteCharacters.length; i++) {
        byteArray[i] = byteCharacters.charCodeAt(i);
    }

    const blob = new Blob([byteArray]);
    const file = new File([blob], fileName,  { type: 'application/octet-stream' , lastModified: new Date()});

    return file;
}


function inputValidation(inputList) {
	var isValid = true;
	$.each(inputList, function(idx, elem){
		if($.trim(elem.value) == ""){
			isValid = false;
			var alertMsg = $(elem).attr("msg") || "필수값";
			customAlert(alertMsg + "(을/를) 입력해주세요.");
			$(elem).focus();
			return false;
		}
	});
	return isValid;
}

// 양수, 음수, 소수점 포함 원단위 포맷 적용
function onlyNumber(elem){
	var regExp = /^(-?)([0-9]*)(\.?[0-9]*)([^0-9]*)/g;
	if(elem.value.trim()){
//		$(elem).val(addCommaStr(deleteCommaStr($(elem).val().replace(regExp, "$1$2$3"))));
		var cleanedValue = elem.value.replace(regExp, "$1$2$3");
        cleanedValue = cleanedValue.replace(/,/g, '').replace(/^0+/, '');
        $(elem).val(addCommaStr(cleanedValue));
	}else{
		$(elem).val(0);
	}
}

// 양수, 음수 포함 원단위 포맷 적용
function onlyInteger(elem){
	var regExp = /^(-?)([0-9]*)([^0-9]*)/g;
	if(elem.value.trim()){
		$(elem).val(addCommaStr(deleteCommaStr($(elem).val().replace(regExp, "$1$2"))));
	}else{
		$(elem).val(0);
	}
}

//양수 원단위 포맷 적용
function onlyPositive(elem){
	var regExp = /^([0-9]*)([^0-9]*)/g;
	if(elem.value.trim()){
		$(elem).val(addCommaStr(deleteCommaStr($(elem).val().replace(regExp, "$1"))));
	}else{
		$(elem).val(0);
	}
}

//0-9(십진수)만 허용
function onlyDecimal(elem){
	if (elem && elem.value && typeof elem.value === "string") {
	    elem.value = elem.value.replace(/[^0-9]/g, "");
	}
//	$(elem).val($(elem).val().replace(/[^0-9]/g,""));
}

// 한글 제거
function exceptKorean(elem){
	if (elem && elem.value && typeof elem.value === "string") {
		elem.value = elem.value.replace(/[ㄱ-ㅎ|ㅏ-ㅣ|가-힣]/g, "");
	}
//	$(elem).val($(elem).val().replace(/[ㄱ-ㅎ|ㅏ-ㅣ|가-힣]/g,""));
}

// 계좌번호 (숫자, 하이픈만 허용)
function onlyBkac(elem){
	if (elem && elem.value && typeof elem.value === "string") {
		$(elem).val($(elem).val().replace(/^[-]|[^0-9-]/gi,""));
	}
}

// 전화번호 포맷 변경
function telNumberFormatter(elem){
	if (elem && elem.value && typeof elem.value === "string") {
		onlyDecimal(elem);
		$(elem).val($(elem).val().replace(/(^02.{0}|^01.{1}|[0-9]{3})([0-9]+)([0-9]{4})/g,"$1-$2-$3"));
	}
}

// 사업자 등록번호 포맷 변경
function crnFormatter(elem){
	onlyDecimal(elem);
	if($(elem).val().length <= 10){
		$(elem).val($(elem).val().replace(/(\d{3})(\d{2})(\d{5})/g, "$1-$2-$3"));
	}else{
	// 개인사업자일경우 주민번호
		$(elem).val($(elem).val().substr(0, 6) + "-" + $(elem).val().substr(6, 7));
	}
}

// 콤마 제거
function deleteComma(elem) {
	if (elem && typeof elem.value === "string") {
	    elem.value = elem.value.replace(/,/g, "");
	}
//	$(elem).val($(elem).val().replace(/,/g, ""));
}

// 원단위 콤마 추가 스트링변수용
function addCommaStr(value) {
	if (value === undefined || value === null) return "";  // 안전장치 추가
	if(typeof value == "number"){
		value = String(parseFloat(value.toFixed(3)));
	}
	let val = value;
    let regExpPattern = new RegExp('([0-9])([0-9][0-9][0-9][,.])');
    let arrNumber = val.split('.');
    arrNumber[0] += '.';

    do {
        arrNumber[0] = arrNumber[0].replace(regExpPattern, '$1,$2');
    } while (regExpPattern.test(arrNumber[0]));

    // 입력시 소수점 밑 세자리수 제한을 위하여 substring(0, 3) 필요.
    return (arrNumber.length > 1) ? arrNumber[0] + arrNumber[1].substring(0, 3) : arrNumber[0].split('.')[0];
}

// 콤마 제거 스트링변수용
function deleteCommaStr(value) {
	if (typeof value !== 'string') return value;

//    return value.toString().replace(/,/g, "");
	let num = value.replace(/[^-0-9,.]/g, '');
    return num.replace(/,/g, '');
}

// 하이픈 제거
function deleteHyphen(elem){
	$(elem).val($(elem).val().replace(/-/g, ""));
}

// 하이픈 제거 스트링변수용
function deleteHyphenStr(value){
	if (value == undefined ) return "";
	return value.replace(/-/g, "");
}

// 권한에 따른 메뉴 보여주기
function setMenuAuth() {
	var formData = {
		"authInfo" : jwt.authInfo,
		"userId"   : jwt.userId
	}
	postAjax("/selectMenuAuth", formData, null, function(data) {
		if (Array.isArray(data?.accessList) && data.accessList.length > 0) {
			checkMenuAuth(data.accessList);
		}
	});
}

function checkMenuAuth(accessList) {
		var html = "";
		var imgIdx = 1;
		$.each(accessList, function(idx, item){
			if(item.upMenuId != "MENU100" && item.menuType == "FOLDER" && item.useYn == 'Y') {
				var iconId = 'icon-menu-0' + imgIdx;
				if (imgIdx >= 10) iconId = 'icon-menu-0' + imgIdx;

				html += '<li>';
				html += '  <svg class="menu-icon" style="width: 20px; height: 20px; vertical-align: middle; fill: currentColor;"><use href="#' + iconId + '"></use></svg>';
				html += '	<a>'+item.menuNm+'</a> <!-- 서브메뉴 -->';
				html += '	<div class="sub_menu">';
				html += '		<dl id="'+item.menuId+'"></dl>';
				html += '	</div>';
				html += '</li>';
				imgIdx++;
			}
		});
		$('.menu').html(html);

		$.each(accessList, function(idx, item){
			if(item.menuType == "GROUP" && item.useYn == 'Y') {
				html = '<dt class="sub-menu-group" data-group-id="'+item.menuId+'">'+item.menuNm+'</dt>';
				$("#"+item.upMenuId).append(html);
			} else if(item.menuType == "HTML" && item.useYn == 'Y') {
				html = '<dl><dd><a href="'+item.menuUrl+'" id="'+item.originId+'" onclick="setCookie(\'menuSaveYn\', \''+item.saveYn+'\', 1); insertPgmHistory(\''+item.menuUrl+'\');">'+item.menuNm+'</a></dd></dl>';
				$("#"+item.upMenuId).append(html);
			}
		});

		// 권한 있는 하위 메뉴가 0건인 빈 GROUP 소제목 자동 숨김
		$(".sub_menu > dl").each(function() {
			$(this).children("dt.sub-menu-group").each(function() {
				var $next = $(this).next();
				if ($next.length === 0 || $next.hasClass("sub-menu-group")) {
					$(this).remove();
				}
			});
		});

		//+, - ==> 문자 바꿀때는 주의할 것 백단에서 Insert, Delete문 분기문자로 인식하고 있음.
		//if (jobType.equals("+")) 이면 insert 처리, else delete 처리
		//id=U99 는 즐겨찾기 메뉴 ID, 제외하고 메뉴앞에 + 표지를 추가함
		$("#U99 a").before('<span class="minus-icon">-</span>');

		//U99의 자손 a태그의 id를 배열로 추가
		let U99DescendantIds = $("#U99 a")
									    .filter(function() {
									        return $(this).attr("id");
									    })
									    .map(function() {
									        return $(this).attr("id");
									    })
									    .get();
		$("dl:not(#U99) > dl > dd > a").each(function() {
			const currentId = $(this).attr("id");
			// #U99의 자손중에 동일 ID가 있는지  확인
		    if (currentId && U99DescendantIds.includes(currentId)) {
		        $(this).before('<span class="minus-icon">-</span>');
		    } else{
		        $(this).before('<span class="plus-icon">+</span>');
		    }
		});


        // +, - 클릭 시 addon() 실행
        $(".plus-icon, .minus-icon").click(function(event) {
            event.stopPropagation(); // 부모 요소로 이벤트 전파 방지
            favoritesMenuControl(this);
        });

		// 현재 페이지 URL 기반 상위/하위 메뉴 자동 추출 및 상단 타이틀 동기화
		try {
			var curPath = location.pathname;
			if (curPath && Array.isArray(accessList) && accessList.length > 0) {
				var curFile = curPath.substring(curPath.lastIndexOf('/') + 1).toLowerCase();
				var matchedItem = null;

				// 1단계: 전체 경로 완전 일치 또는 끝부분 일치 우선 검색 (즐겨찾기 U99 제외)
				for (var i = 0; i < accessList.length; i++) {
					var mItem = accessList[i];
					if (mItem.menuType === 'HTML' && mItem.upMenuId !== 'U99' && mItem.menuUrl) {
						var pureUrl = mItem.menuUrl.split('?')[0].split('#')[0].trim();
						if (pureUrl && (curPath === pureUrl || curPath.endsWith(pureUrl) || pureUrl.endsWith(curPath))) {
							matchedItem = mItem;
							break;
						}
					}
				}

				// 2단계: 1단계 실패 시 파일명 일치 검색 (즐겨찾기 U99 제외)
				if (!matchedItem && curFile) {
					for (var i = 0; i < accessList.length; i++) {
						var mItem = accessList[i];
						if (mItem.menuType === 'HTML' && mItem.upMenuId !== 'U99' && mItem.menuUrl) {
							var pureUrl = mItem.menuUrl.split('?')[0].split('#')[0].trim();
							var targetFile = pureUrl.substring(pureUrl.lastIndexOf('/') + 1).toLowerCase();
							if (targetFile && curFile === targetFile) {
								matchedItem = mItem;
								break;
							}
						}
					}
				}

				// 3단계: 매칭 성공 시 상위메뉴(FOLDER) 탐색 및 상단 영역 동기화
				if (matchedItem) {
					var subMenuNm = matchedItem.menuNm;
					var menuNm = "";
					for (var j = 0; j < accessList.length; j++) {
						if (accessList[j].menuId === matchedItem.upMenuId) {
							menuNm = accessList[j].menuNm;
							break;
						}
					}
					if (menuNm) {
						$('#topMenu').text(menuNm);
					}
					if (subMenuNm) {
						$('#topSubMenu').text(subMenuNm);
						$("#head_area #title").html(subMenuNm);
						document.title = subMenuNm;
					}
				}
			}
		} catch (e) {
			console.warn("메뉴 자동 추출 실패:", e);
		}

		// 전 화면 공통: 상단 contents no_bg에 즐겨찾기 바로가기 툴바 자동 렌더링
		try {
			initGlobalQuickFavoriteMenu(accessList);
		} catch (e) {
			console.warn("상단 즐겨찾기 바로가기 렌더링 실패:", e);
		}

		// 전 화면 공통: 좌측 즐겨찾기 상단 메뉴 빠른검색 초기화
		try {
			initGlobalMenuSearch(accessList);
		} catch (e) {
			console.warn("좌측 메뉴 검색 초기화 실패:", e);
		}
	}

/**
 * 전 화면 공통: 좌측 사이드바 즐겨찾기 상단 메뉴 검색(메뉴명 / 화면코드) 및 즉시 실행
 * - 로그인 사용자 권한이 있는 accessList(menuType='HTML', useYn='Y')만 검색 대상으로 색인
 * - 위/아래 방향키, Enter 즉시 실행, ESC 닫기, 외부 클릭 닫기 지원
 */
function initGlobalMenuSearch(accessList) {
	var $wrap = $('#menu_search_wrap');
	var $input = $('#globalMenuSearchInput');
	var $clear = $('#globalMenuSearchClear');
	var $results = $('#globalMenuSearchResults');
	if ($wrap.length === 0 || $input.length === 0 || $results.length === 0) return;

	var folderNameMap = {};
	if (Array.isArray(accessList)) {
		for (var fi = 0; fi < accessList.length; fi++) {
			var fItem = accessList[fi];
			if (!fItem || fItem.menuType !== 'FOLDER' || fItem.useYn !== 'Y' || !fItem.menuId) continue;
			// 관리자(MENU100), 즐겨찾기(U99), 모바일 폴더 제외 — 일반 사용자 메뉴 폴더만 허용
			if (fItem.upMenuId === 'MENU100' || fItem.menuId === 'MENU100' || fItem.menuId === 'U99') continue;
			if (fItem.upMenuId && fItem.upMenuId !== 'U00') continue;
			if (/모바일/i.test(fItem.menuNm || '') || /\/mobile\//i.test(fItem.menuUrl || '')) continue;
			folderNameMap[fItem.menuId] = fItem.menuNm || '';
		}
	}

	var searchIndex = [];
	var seenKey = {};
	if (Array.isArray(accessList)) {
		for (var i = 0; i < accessList.length; i++) {
			var item = accessList[i];
			if (!item || item.menuType !== 'HTML' || item.useYn !== 'Y') continue;
			// 일반 사용자 메뉴 폴더(U00 하위)에 속한 항목만 색인 (관리자·즐겨찾기·모바일 폴더 제외)
			if (!item.upMenuId || !folderNameMap[item.upMenuId]) continue;
			var rawUrl = $.trim(item.menuUrl || '');
			var rawNm = $.trim(item.menuNm || '');
			if (!rawUrl || rawUrl === '-' || !rawNm) continue;
			if (/^-+$/.test(rawNm)) continue; // 임시 구분선 더미 제외

			var pureUrl = rawUrl.split('?')[0].split('#')[0].trim();
			// 모바일 전용 경로 및 모바일 화면(*_M.html) 제외
			if (/\/mobile\//i.test(pureUrl) || /_m\.html?$/i.test(pureUrl)) continue;
			var fileName = pureUrl.substring(pureUrl.lastIndexOf('/') + 1);
			var screenCode = fileName.replace(/\.html?$/i, '');
			var dedupeKey = pureUrl.toLowerCase() + '|' + rawNm;
			if (seenKey[dedupeKey]) continue;
			seenKey[dedupeKey] = true;

			var parentNm = folderNameMap[item.upMenuId] || '';
			searchIndex.push({
				menuId: item.originId || item.menuId || '',
				menuNm: rawNm,
				menuNmLower: rawNm.toLowerCase(),
				menuNmCompact: rawNm.replace(/\s+/g, '').toLowerCase(),
				screenCode: screenCode,
				screenCodeLower: screenCode.toLowerCase(),
				parentNm: parentNm,
				parentNmLower: parentNm.toLowerCase(),
				menuIdLower: String(item.originId || item.menuId || '').toLowerCase(),
				menuUrl: rawUrl,
				saveYn: item.saveYn || 'Y'
			});
		}
	}

	var currentMatches = [];
	var activeIdx = -1;

	function escapeHtmlText(str) {
		return String(str || '')
			.replace(/&/g, '&amp;')
			.replace(/</g, '&lt;')
			.replace(/>/g, '&gt;')
			.replace(/"/g, '&quot;');
	}

	function highlightText(text, tokens) {
		var safe = escapeHtmlText(text);
		if (!tokens || tokens.length === 0) return safe;
		var escapedTokens = [];
		for (var t = 0; t < tokens.length; t++) {
			if (tokens[t]) {
				escapedTokens.push(tokens[t].replace(/[.*+?^${}()|[\]\\]/g, '\\$&'));
			}
		}
		if (escapedTokens.length === 0) return safe;
		var re = new RegExp('(' + escapedTokens.join('|') + ')', 'gi');
		return safe.replace(re, '<mark>$1</mark>');
	}

	function executeMenuItem(item) {
		if (!item || !item.menuUrl) return;
		setCookie('menuSaveYn', item.saveYn || 'Y', 1);
		if (typeof insertPgmHistory === 'function') {
			insertPgmHistory(item.menuUrl);
		}
		location.href = item.menuUrl;
	}

	function updateActiveItem(newIdx) {
		var $items = $results.find('.menu-search-item');
		if ($items.length === 0) {
			activeIdx = -1;
			return;
		}
		if (newIdx < 0) newIdx = $items.length - 1;
		if (newIdx >= $items.length) newIdx = 0;
		activeIdx = newIdx;
		$items.removeClass('active');
		var $active = $items.eq(activeIdx).addClass('active');
		if ($active.length && $active[0].scrollIntoView) {
			$active[0].scrollIntoView({ block: 'nearest' });
		}
	}

	function closeResults() {
		$results.hide().empty();
		currentMatches = [];
		activeIdx = -1;
	}

	function renderSearchResults(keyword) {
		var trimmed = $.trim(keyword || '');
		$clear.toggle(trimmed.length > 0);
		if (!trimmed) {
			closeResults();
			return;
		}

		var tokens = trimmed.toLowerCase().split(/\s+/).filter(Boolean);
		var compactQuery = trimmed.replace(/\s+/g, '').toLowerCase();
		var scored = [];

		for (var i = 0; i < searchIndex.length; i++) {
			var entry = searchIndex[i];
			var allMatch = true;
			var bestRank = 99;

			for (var t = 0; t < tokens.length; t++) {
				var tk = tokens[t];
				var inNm = entry.menuNmLower.indexOf(tk) !== -1 || entry.menuNmCompact.indexOf(tk) !== -1;
				var inCode = entry.screenCodeLower.indexOf(tk) !== -1;
				var inParent = entry.parentNmLower.indexOf(tk) !== -1;
				var inId = entry.menuIdLower.indexOf(tk) !== -1;

				if (!inNm && !inCode && !inParent && !inId) {
					allMatch = false;
					break;
				}
			}

			if (!allMatch) {
				if (entry.menuNmCompact.indexOf(compactQuery) === -1 && entry.screenCodeLower.indexOf(compactQuery) === -1) {
					continue;
				}
			}

			if (entry.screenCodeLower === compactQuery || entry.menuNmCompact === compactQuery) {
				bestRank = 1;
			} else if (entry.menuNmCompact.indexOf(compactQuery) === 0 || entry.screenCodeLower.indexOf(compactQuery) === 0) {
				bestRank = 2;
			} else if (entry.menuNmLower.indexOf(tokens[0]) !== -1 || entry.menuNmCompact.indexOf(compactQuery) !== -1) {
				bestRank = 3;
			} else if (entry.screenCodeLower.indexOf(tokens[0]) !== -1) {
				bestRank = 4;
			} else {
				bestRank = 5;
			}

			scored.push({ entry: entry, rank: bestRank, order: i });
		}

		scored.sort(function(a, b) {
			if (a.rank !== b.rank) return a.rank - b.rank;
			return a.order - b.order;
		});

		currentMatches = scored.slice(0, 30).map(function(x) { return x.entry; });
		activeIdx = currentMatches.length > 0 ? 0 : -1;

		if (currentMatches.length === 0) {
			$results.html('<div class="menu-search-empty">검색 결과가 없습니다.</div>').show();
			return;
		}

		var outHtml = '';
		for (var m = 0; m < currentMatches.length; m++) {
			var it = currentMatches[m];
			var cls = 'menu-search-item' + (m === 0 ? ' active' : '');
			outHtml += '<a class="' + cls + '" href="' + escapeHtmlText(it.menuUrl) + '" data-idx="' + m + '" role="option">'
				+ '<span class="menu-search-item-title" title="' + escapeHtmlText(it.menuNm) + '">' + highlightText(it.menuNm, tokens) + '</span>'
				+ '<span class="menu-search-item-meta">'
				+ '<span class="menu-search-item-parent">' + highlightText(it.parentNm || '메뉴', tokens) + '</span>'
				+ '<span class="menu-search-item-code">' + highlightText(it.screenCode, tokens) + '</span>'
				+ '</span>'
				+ '</a>';
		}
		$results.html(outHtml).show();
	}

	$input.off('.globalMenuSearch')
		.on('input.globalMenuSearch', function() {
			renderSearchResults($(this).val());
		})
		.on('focus.globalMenuSearch', function() {
			if ($.trim($(this).val()).length > 0) {
				renderSearchResults($(this).val());
			}
		})
		.on('keydown.globalMenuSearch', function(e) {
			if (e.keyCode === 40) { // ArrowDown
				if (currentMatches.length > 0) {
					e.preventDefault();
					updateActiveItem(activeIdx + 1);
				}
			} else if (e.keyCode === 38) { // ArrowUp
				if (currentMatches.length > 0) {
					e.preventDefault();
					updateActiveItem(activeIdx - 1);
				}
			} else if (e.keyCode === 13) { // Enter
				if (currentMatches.length > 0) {
					e.preventDefault();
					var target = currentMatches[activeIdx >= 0 ? activeIdx : 0];
					executeMenuItem(target);
				}
			} else if (e.keyCode === 27) { // Escape
				e.preventDefault();
				$(this).val('');
				$clear.hide();
				closeResults();
				$(this).blur();
			}
		});

	$clear.off('.globalMenuSearch').on('click.globalMenuSearch', function(e) {
		e.stopPropagation();
		$input.val('').focus();
		$clear.hide();
		closeResults();
	});

	$results.off('.globalMenuSearch')
		.on('mouseenter.globalMenuSearch', '.menu-search-item', function() {
			var idx = Number($(this).attr('data-idx'));
			if (!isNaN(idx)) {
				activeIdx = idx;
				$results.find('.menu-search-item').removeClass('active');
				$(this).addClass('active');
			}
		})
		.on('click.globalMenuSearch', '.menu-search-item', function(e) {
			var idx = Number($(this).attr('data-idx'));
			var target = currentMatches[idx];
			if (!target) return;
			setCookie('menuSaveYn', target.saveYn || 'Y', 1);
			if (typeof insertPgmHistory === 'function') {
				insertPgmHistory(target.menuUrl);
			}
			// Ctrl/Shift/Cmd 클릭은 브라우저 새 탭 열기 허용, 일반 클릭은 즉시 이동
			if (!e.ctrlKey && !e.metaKey && !e.shiftKey) {
				e.preventDefault();
				location.href = target.menuUrl;
			}
		});

	$(document).off('mousedown.globalMenuSearch').on('mousedown.globalMenuSearch', function(e) {
		if ($(e.target).closest('#menu_search_wrap').length === 0) {
			closeResults();
		}
	});
}

/**
 * 전 화면 공통: 상단 contents no_bg 영역에 즐겨찾기 바로가기 툴바 자동 렌더링
 * - 기존 도움말, 초기화, 검색 등 우측 버튼들은 우측에 고정 유지
 * - 앞에서부터 즐겨찾기 버튼들이 순서대로 생성
 * - 버튼이 넘치면 좌우 꺽세(< >) 버튼이 노출되어 스크롤 네비게이션 제공
 */
function initGlobalQuickFavoriteMenu(accessList) {
	// 모달 팝업 내부 또는 contents no_bg가 없는 화면은 제외
	if ($('#main_area .contents.no_bg').length === 0) return;
	if (location.pathname.indexOf('P0') !== -1 || $('body').hasClass('popup-window')) return;

	var favList = [];
	if (Array.isArray(accessList)) {
		for (var i = 0; i < accessList.length; i++) {
			var m = accessList[i];
			if (m.upMenuId === 'U99' && m.menuType === 'HTML' && m.useYn === 'Y' && m.menuUrl && m.menuUrl !== '-') {
				favList.push(m);
			} else if (m.upMenuId === 'U99' || (m.menuUrl && m.menuUrl !== '-' && !m.upMenuId)) {
				favList.push(m);
			}
		}
	}

	// 즐겨찾기 목록이 있으면 sessionStorage에 캐싱 (화면 전환 시 지연 없는 즉시 렌더링용)
	if (favList.length > 0) {
		try {
			sessionStorage.setItem('GBS:favListCache', JSON.stringify(favList));
		} catch (e) {}
	}

	var $contentsNoBg = $('#main_area .contents.no_bg').first();
	var $wrapper = $('#globalQuickMenuWrapper');

	// 즐겨찾기 메뉴가 없으면 기존 래퍼 제거 및 flex 클래스 해제
	if (favList.length === 0) {
		if ($wrapper.length > 0) $wrapper.remove();
		$contentsNoBg.removeClass('has-quick-menu');
		return;
	}

	$contentsNoBg.addClass('has-quick-menu');

	if ($wrapper.length === 0) {
		var wrapperHtml = '<div id="globalQuickMenuWrapper" class="global-quick-menu-wrapper">'
		                + '  <button type="button" id="globalQuickScrollLeft" class="global-quick-scroll-btn" onclick="scrollGlobalQuickMenu(-200);" title="이전 즐겨찾기">'
		                + '    <i class="fas fa-chevron-left"></i>'
		                + '  </button>'
		                + '  <div id="globalQuickScrollContainer" class="global-quick-scroll-container"></div>'
		                + '  <button type="button" id="globalQuickScrollRight" class="global-quick-scroll-btn" onclick="scrollGlobalQuickMenu(200);" title="다음 즐겨찾기">'
		                + '    <i class="fas fa-chevron-right"></i>'
		                + '  </button>'
		                + '</div>';
		$contentsNoBg.prepend(wrapperHtml);
	}

	var $container = $('#globalQuickScrollContainer');
	$container.empty();

	// 사용자가 드래그하여 저장해 둔 순서대로 정렬 적용
	favList = sortFavListBySavedOrder(favList);

	var curPath = location.pathname;
	$.each(favList, function(idx, item) {
		var menuKey = item.originId || item.menuId;
		var isActive = false;
		if (curPath && item.menuUrl) {
			var pureUrl = item.menuUrl.split('?')[0].split('#')[0].trim();
			if (pureUrl && (curPath === pureUrl || curPath.endsWith(pureUrl) || pureUrl.endsWith(curPath))) {
				isActive = true;
			}
		}
		var activeCls = isActive ? " active-menu" : "";

		var btnHtml = '<a href="' + item.menuUrl + '" class="global-quick-item' + activeCls + '" id="gquick_' + menuKey + '" '
		            + 'draggable="true" data-menu-key="' + menuKey + '" '
		            + 'onclick="setCookie(\'menuSaveYn\', \'' + (item.saveYn || 'Y') + '\', 1); if (typeof insertPgmHistory === \'function\') insertPgmHistory(\'' + item.menuUrl + '\');" '
		            + 'title="' + item.menuNm + ' (드래그하여 순서 변경)">'
		            + '<button type="button">'
		            + '<i class="far fa-star" style="color: #f59f00; margin-right: 4px;"></i>' + item.menuNm
		            + '</button>'
		            + '</a>';
		$container.append(btnHtml);
	});

	// 마우스 드래그 앤 드롭 순서 변경 이벤트 바인딩
	bindQuickMenuDragAndDrop($container);

	// 스크롤 및 리사이즈 이벤트 바인딩
	$container.off('scroll.quick wheel.quick').on('scroll.quick', updateGlobalQuickScrollButtons);
	$container.on('wheel.quick', function(e) {
		if (this.scrollWidth > this.clientWidth) {
			e.preventDefault();
			this.scrollLeft += e.originalEvent.deltaY;
			updateGlobalQuickScrollButtons();
		}
	});

	$(window).off('resize.globalQuick').on('resize.globalQuick', updateGlobalQuickScrollButtons);

	setTimeout(updateGlobalQuickScrollButtons, 60);
}

/**
 * 저장된 드래그 순서에 따라 즐겨찾기 목록 정렬
 */
function sortFavListBySavedOrder(favList) {
	try {
		var storageKey = 'GBS:favMenuOrder:' + (typeof jwt !== "undefined" && jwt.userId ? jwt.userId : 'common');
		var savedOrderStr = localStorage.getItem(storageKey);
		if (!savedOrderStr) return favList;
		var savedOrder = JSON.parse(savedOrderStr);
		if (!Array.isArray(savedOrder) || savedOrder.length === 0) return favList;

		favList.sort(function(a, b) {
			var keyA = a.originId || a.menuId;
			var keyB = b.originId || b.menuId;
			var idxA = savedOrder.indexOf(keyA);
			var idxB = savedOrder.indexOf(keyB);
			if (idxA === -1 && idxB === -1) return 0;
			if (idxA === -1) return 1;
			if (idxB === -1) return -1;
			return idxA - idxB;
		});
	} catch (e) {}
	return favList;
}

/**
 * 즐겨찾기 버튼 드래그 앤 드롭 순서 변경 바인딩
 */
function bindQuickMenuDragAndDrop($container) {
	var draggedElem = null;
	var isDraggingState = false;

	$container.find('.global-quick-item').off('dragstart dragend click').on('dragstart', function(e) {
		draggedElem = this;
		isDraggingState = true;
		$(this).addClass('is-dragging');
		if (e.originalEvent && e.originalEvent.dataTransfer) {
			e.originalEvent.dataTransfer.effectAllowed = 'move';
			e.originalEvent.dataTransfer.setData('text/plain', $(this).attr('data-menu-key') || '');
		}
	}).on('dragend', function() {
		$(this).removeClass('is-dragging');
		draggedElem = null;
		saveGlobalQuickMenuOrder();
		updateGlobalQuickScrollButtons();
		setTimeout(function() {
			isDraggingState = false;
		}, 100);
	}).on('click', function(e) {
		// 드래그 직후 실수로 페이지 이동이 발생하는 현상 방지
		if (isDraggingState) {
			e.preventDefault();
			e.stopImmediatePropagation();
			return false;
		}
	});

	$container.off('dragover.quick drop.quick').on('dragover.quick', function(e) {
		e.preventDefault();
		if (!draggedElem) return;
		if (e.originalEvent && e.originalEvent.dataTransfer) {
			e.originalEvent.dataTransfer.dropEffect = 'move';
		}

		var target = e.target.closest('.global-quick-item');
		if (target && target !== draggedElem && target.parentNode === this) {
			var rect = target.getBoundingClientRect();
			var isAfter = (e.clientX - rect.left) / (rect.right - rect.left) > 0.5;
			if (isAfter) {
				target.after(draggedElem);
			} else {
				target.before(draggedElem);
			}
		}
	});
}

/**
 * 드래그로 변경된 즐겨찾기 버튼 순서를 localStorage에 저장
 */
function saveGlobalQuickMenuOrder() {
	var order = [];
	$('#globalQuickScrollContainer .global-quick-item').each(function() {
		var key = $(this).attr('data-menu-key');
		if (key) order.push(key);
	});
	try {
		var storageKey = 'GBS:favMenuOrder:' + (typeof jwt !== "undefined" && jwt.userId ? jwt.userId : 'common');
		localStorage.setItem(storageKey, JSON.stringify(order));
	} catch (e) {}
}

/**
 * 바로가기 컨테이너 스크롤 이동 함수
 */
function scrollGlobalQuickMenu(offset) {
	var container = document.getElementById('globalQuickScrollContainer');
	if (!container) return;
	container.scrollBy({ left: offset, behavior: 'smooth' });
	setTimeout(updateGlobalQuickScrollButtons, 250);
}

/**
 * 좌우 꺽세(<>) 버튼 노출 및 활성/비활성 상태 갱신
 */
function updateGlobalQuickScrollButtons() {
	var container = document.getElementById('globalQuickScrollContainer');
	if (!container) return;

	var $btnLeft = $('#globalQuickScrollLeft');
	var $btnRight = $('#globalQuickScrollRight');

	// 자식 버튼들이 컨테이너 너비를 초과하는지 여부
	var hasOverflow = container.scrollWidth > (container.clientWidth + 2);

	if (hasOverflow) {
		$btnLeft.show();
		$btnRight.show();

		var atLeft = container.scrollLeft <= 2;
		var atRight = container.scrollLeft + container.clientWidth >= container.scrollWidth - 2;

		$btnLeft.prop('disabled', atLeft);
		$btnRight.prop('disabled', atRight);
	} else {
		$btnLeft.hide();
		$btnRight.hide();
	}
}


function favoritesMenuControl(obj){
	const jobType = $(obj).text().trim();	//+,- 텍스트 추출
    const $nextA = $(obj).next('a');
    const menuText = $nextA.length ? $nextA.text().trim() : '';
    const menuId = $nextA.length ? $nextA.attr('id') : '';

    if (!menuId) return false;

	var param = {
		"jobType" 	: jobType,
		"menuId" 	: menuId,
		"menuText" 	: menuText,
		"userId"	: jwt.userId
	};
	postAjaxSync("/admin/cm/cm01/favoritesMenuControl", param , null,  function(data){
		let resultCode = data.resultCode;
		if (resultCode == 200) {
			//즐겨찾기 추가 삭제 완료
			setMenuAuth();	//메뉴정보 갱신
		} else {
			customAlert(data.resultMessage);
		}
	})

}

//로그아웃
function logoutClick(){
	try {
		for (var i = localStorage.length - 1; i >= 0; i--) {
			var key = localStorage.key(i);
			if (key && key.indexOf("GBS:todoCnt:") === 0) {
				localStorage.removeItem(key);
			}
		}
	} catch (e) {}

	localStorage.removeItem("access_token");
	localStorage.removeItem("authArr");

	deleteCookie("menuIdx");
	deleteCookie("menuSaveYn");
	$.ajax({
	    type: "GET",
	    url: "/customLogout?userId=" + jwt.userId,
	    beforeSend: function (request) {
            request.setRequestHeader("Authorization", authorizationToken);
        },
	    xhrFields: { withCredentials: true },
	    success: function() {
	        location.href = connErrorUrl; //접속 기기에 다른 로그인 Page로 이동
	    }
	});
//	location.href = "/";
}

//공통코드 검색 함수
function setCommonSelect(selectArr){
	$.each(selectArr, function(idx, elem){
		var param = {
			"codeKind" : $(elem).data('kind'),
			"codeRprc" : $(elem).data('rprc'),
			"codeEtc"  : $(elem).data('etc'),
			"codeDesc" : $(elem).data('desc')
		};
		postAjaxSync("/admin/cm/cm05/selectChildCodeList", param , null,  function(data){
			var optionHtml = '';
			var codeList = data.childCodeList;
			$.each(codeList, function (index, item){
//				if ($(elem).data('kind') == 'CO') {	//회사코드인 경우 관리회사만 가능 함.
//				if ($(elem).attr('ID') == 'coCd_S') {	//회사코드인 경우 관리회사만 가능 함.
//					if (jwt.mngCoCd.includes(item.codeId)) {
////						console.log('관리회사입니다.');
//					} else {
////						console.log('조회불가 회사입니다.');
//						return ;
//					}
//				}
				optionHtml += '<option value="'+item.codeId+'" data-rprc="'+item.codeRprc+'" data-etc="'+item.codeEtc+'" data-desc="'+item.codeDesc+'" data-dz-code="'+item.dzCode+'">';
				optionHtml += item.codeNm;
				optionHtml += '</option>';
			});
			$(elem).find("option:gt(0)").remove();
			$(elem).append(optionHtml);
		})
	})
}

/**
 * 좌측 GNB 메뉴 접기/펼치기 상태 제어 및 영구 유지
 */
function setMenuCollapseState(isCollapsed, triggerResize) {
	var preStyle = document.getElementById('gbs-menu-collapse-prestyle');
	if (isCollapsed) {
		$('#head_area').addClass('off');
		$('#top_area').addClass('on');
		$('#main_area').addClass('on');
		if (!preStyle) {
			try {
				var style = document.createElement('style');
				style.id = 'gbs-menu-collapse-prestyle';
				style.textContent =
					'#head_area { display: none !important; } ' +
					'.menu_off { left: 0 !important; } ' +
					'.menu_off .off_btn::before { transform: rotate(270deg) !important; } ' +
					'#top_area { margin-left: 15px !important; width: calc(100% - 15px) !important; } ' +
					'#main_area { margin-left: 15px !important; width: calc(100% - 15px) !important; }';
				(document.head || document.documentElement).appendChild(style);
			} catch (e) {}
		}
	} else {
		$('#head_area').removeClass('off');
		$('#top_area').removeClass('on');
		$('#main_area').removeClass('on');
		if (preStyle) {
			preStyle.remove();
		}
	}

	if (triggerResize) {
		setTimeout(function() {
			$(window).trigger('resize');
			try {
				if (typeof gridView !== 'undefined' && gridView && gridView.target && typeof gridView.target.align === 'function') {
					gridView.target.align();
				}
			} catch (e) {}
		}, 80);
	}
}

function getMenuCollapseState() {
	try {
		return localStorage.getItem('GBS:menuCollapsed') === 'Y';
	} catch (e) {
		return false;
	}
}

function mainDefaultLoad(menuNm, subMenuNm) {
	// 1. 이전 저장된 메뉴 접힘/펼침 상태 즉시 복원
	var isMenuCollapsed = getMenuCollapseState();
	setMenuCollapseState(isMenuCollapsed, false);

	// 2. 캐시된 즐겨찾기 목록이 있으면 AJAX 대기 없이 즉시 상단 툴바 렌더링 (화면 이동 시 번쩍임/들썩임 완전 제거)
	try {
		var cachedFav = sessionStorage.getItem('GBS:favListCache');
		if (cachedFav) {
			var cachedList = JSON.parse(cachedFav);
			if (Array.isArray(cachedList) && cachedList.length > 0) {
				initGlobalQuickFavoriteMenu(cachedList);
			}
		}
	} catch (e) {}

	// left
	$("#head_area").load("/static/html/header.html", function(){
		if (subMenuNm) $("#head_area #title").html(subMenuNm);
	});
	if ($('.menu_off').length === 0) {
		$("#head_area").after('<div class="menu_off"><a class="off_btn" href="javascript:void(0);" title="메뉴 접기/펼치기"></a></div>');
	}

	// off_btn 클릭 시 토글 및 localStorage 영구 저장
	$('.off_btn').off('click.menuToggle').on('click.menuToggle', function (e) {
		// 사용자의 직접적인 마우스 클릭(e.originalEvent 존재)인 경우에만 토글 및 저장
		// 개별 화면 스크립트에서 임의로 호출하는 $('.off_btn').click()에 의해 이전 상태가 풀리거나 뒤집히는 것을 방지
		if (!e.originalEvent) {
			return;
		}
		var currentCollapsed = $('#head_area').hasClass('off');
		var nextCollapsed = !currentCollapsed;
		setMenuCollapseState(nextCollapsed, true);
		try {
			localStorage.setItem('GBS:menuCollapsed', nextCollapsed ? 'Y' : 'N');
		} catch (err) {}
	});

	// top
	$("#top_area").load("/static/html/top.html", function(){
		if (menuNm) $('#topMenu').text(menuNm);
		if (subMenuNm) $('#topSubMenu').text(subMenuNm);
		$("#topUserNm").text(jwt.userNm);
		setMenuAuth();
		if (typeof initTopFlowBar === 'function') initTopFlowBar();
	});

	//메뉴 off 시 메인그리드 리플레쉬 그리드 이름 gridView 사용시 적용
	$(".menu_off").off("click.refreshGrid").on("click.refreshGrid", function(){
		if($(".menu_off").css("left") == "0px") {
			try {
				gridView.initView().setData(0);
			} catch (err){
			}
		}
	});
}

function dateToStr(str) {
	var format = new Date(str);
    var year = format.getFullYear();
    var month = format.getMonth() + 1;
    if(month<10) month = '0' + month;
    var date = format.getDate();
    if(date<10) date = '0' + date;
    var hour = format.getHours();
    if(hour<10) hour = '0' + hour;
    var min = format.getMinutes();
    if(min<10) min = '0' + min;
    var sec = format.getSeconds();
    if(sec<10) sec = '0' + sec;
    return year + "-" + month + "-" + date;
}

function lastWeek() {
	  var d = new Date()
	  var dayOfMonth = d.getDate()
	  d.setDate(dayOfMonth - 7)
	  return dateToStr(d)
}

function before30day() {
	  var d = new Date()
	  var dayOfMonth = d.getDate()
	  d.setDate(dayOfMonth - 30)
	  return dateToStr(d)
}
function after30day() {
	  var d = new Date()
	  var dayOfMonth = d.getDate()
	  d.setDate(dayOfMonth + 30)
	  return dateToStr(d)
}

function formatDate(date) {
	var myMonth = date.getMonth() + 1;
	var myWeekDay = date.getDate();

	var addZero = function(num) {
		if (num < 10) {
			num = "0" + num;
		}
		return num;
	}
	var md = addZero(myMonth) + "-" + addZero(myWeekDay);
	return md;
}

function getMonth(type) {
	var now = new Date();
	var nowYear = now.getYear();
	var returnDate;
	if(type == "S") {
		returnDate = new Date(now.getYear(), now.getMonth(), 1);
	} else {
		returnDate = new Date(now.getYear(), now.getMonth() + 1, 0);
	}
	nowYear += (nowYear < 2000) ? 1900 : 0;
	return nowYear + "-" + formatDate(returnDate);
}

function dateValidation() {
	if($(".input_calendar")[0].value > $(".input_calendar")[1].value) {
		customAlert("날짜를 확인해주세요");
		$(".input_calendar")[0].value = "";
		return;
	} else {
		$(".datepicker").remove();
	}
}

 //new Date(json.createDt).format("yyyy-MM-dd");
Date.prototype.format = function(f) {
    if (!this.valueOf()) return " ";

    var weekName = ["일요일", "월요일", "화요일", "수요일", "목요일", "금요일", "토요일"];
    var d = this;

    return f.replace(/(yyyy|yy|MM|dd|E|hh|mm|ss|a\/p)/gi, function($1) {
        switch ($1) {
            case "yyyy": return d.getFullYear();
            case "yy": return (d.getFullYear() % 1000).zf(2);
            case "MM": return (d.getMonth("S") + 1).zf(2);
            case "dd": return d.getDate().zf(2);
            case "E": return weekName[d.getDay()];
            case "HH": return d.getHours().zf(2);
            case "hh": return ((h = d.getHours() % 12) ? h : 12).zf(2);
            case "mm": return d.getMinutes().zf(2);
            case "ss": return d.getSeconds().zf(2);
            case "a/p": return d.getHours() < 12 ? "오전" : "오후";
            default: return $1;
        }
    });
};
String.prototype.string = function(len){var s = '', i = 0; while (i++ < len) { s += this; } return s;};
String.prototype.zf = function(len){return "0".string(len - this.length) + this;};
Number.prototype.zf = function(len){return this.toString().zf(len);};


// 양수만 입력
function naturalNumber(elem){
	$(elem).val($(elem).val().replace(/[^0-9]/g,""));
}


// 날짜 입력 (hypen 없이 8숫자입력)
function dateMask(elem){

	naturalNumber(elem);

	var date = elem.value;

    if (date == "" || date == null || date.length < 5) {
      elem.value = date;
      return;
    }

    var DataFormat = "";
    var RegPhonNum = "";

    // 날짜 포맷(yyyy-mm-dd) 만들기
    if (date.length <= 6) {
      DataFormat = "$1-$2"; // 포맷을 바꾸려면 이곳을 변경
      RegPhonNum = /([0-9]{4})([0-9]+)/;
    } else if (date.length <= 8) {
      DataFormat = "$1-$2-$3"; // 포맷을 바꾸려면 이곳을 변경
      RegPhonNum = /([0-9]{4})([0-9]{2})([0-9]+)/;
    }

    date = date.replace(RegPhonNum, DataFormat);

    elem.value = date;

    // 모두 입력됐을 경우 날짜 유효성 확인
    if (date.length == 10) {

      var isVaild = true;

      if (isNaN(Date.parse(date))) {
        // 유효 날짜 확인 여부
        isVaild = false;
      } else {

        // 년, 월, 일 0 이상 여부 확인
        var date_sp = date.split("-");
        date_sp.forEach(function(sp) {
          if (parseInt(sp) == 0) {
            isVaild = false;
          }
        });

        // 마지막 일 확인
        var last = new Date(new Date(date).getFullYear(), new Date(date).getMonth()+1, 0);
        // 일이 달의 마지막날을 초과했을 경우 다음달로 자동 전환되는 현상이 있음 (예-2월 30일 -> 3월 1일)
        if (parseInt(date_sp[1]) != last.getMonth()+1) {
					var date_sp2 = date_sp.slice(0);
					date_sp2[2] = '01';
					var date2 = date_sp2.join("-");
					last = new Date(new Date(date2).getFullYear(), new Date(date2).getMonth()+1, 0);
				}
        if (last.getDate() < parseInt(date_sp[2])) {
          isVaild = false;
        }
      }

      if (!isVaild) {
        customAlert("잘못된 날짜입니다. \n다시 입력하세요.");
        elem.value = "";
        elem.focus();
        return;
      }
    }
}

function insertPgmHistory(url) {
	var formData = {
		"id" : jwt.userId,
		"name" : jwt.userNm,
		"pgmId" : url.substr(url.lastIndexOf("/")+1).replace(".html", "")
	}
	postAjax("/admin/cm/cm06/insertPgmHistory", formData, null, function(data){

	});
}

function callReport(fileName, arg, width, height, reporttitle){
	if (arg && arg.indexOf("wasUrl#") === -1) {
		arg += "wasUrl#" + window.location.origin + "#";
	}
	var url = ubiprefix + "/ubihtml.jsp";
	url += "?file="+fileName;
	url += "&arg="+encodeURIComponent(arg);
	if( typeof(reporttitle) != "undefined" ) {
		url += "&reporttitle="+encodeURIComponent(reporttitle);
	}
	if (width ==""){
		width = 900;
	}
	if (height ==""){
		height = 900;
	}
	popCenter(url, "report", width, height, "yes");
}

function popCenter(url, name, width, height, scroll) {
	var str = "height=" + height + ",innerHeight=" + height;
	str += ",width=" + width + ",innerWidth=" + width;
	str += ",status=no,scrollbars=" + scroll;

	if (window.screen)
	{
		var ah = screen.availHeight - 30;
		var aw = screen.availWidth - 10;

		var xc = (aw - width) / 2;
		var yc = (ah - height) / 2;

		str += ",left=" + xc + ",screenX=" + xc;
		str += ",top=" + yc + ",screenY=" + yc;
	}

	return window.open(url, name, str);
}

// 주소창 파라미터 받기
$.urlParam = function(name){
    var results = new RegExp('[\?&]' + name + '=([^&#]*)').exec(window.location.href);
    if(results){
     return results[1] || 0;
    } else {
     return null;
    }
}


function authChk(menuUrl){
//	if (deviceType != 'phone') {	//모바일일경우 제외
		applyResponsiveViewport.applyResponsive(1920, {mode: 'physical', designHeight: 911, lockScale:false, scalable:true });
//	}	 else {
//	  // **PC/노트북/외부 모니터는** meta를 1.0 고정 (뷰포트 건드리지 않음)
//	  var meta = document.querySelector('meta[name="viewport"]');
//	  if (!meta) {
//	    meta = document.createElement('meta');
//	    meta.name = 'viewport';
//	    document.head.appendChild(meta);
//	  }
//	  meta.setAttribute('content', 'width=device-width, initial-scale=1');
//	}

	if(!menuUrl){
		var url = window.location.pathname;
		menuUrl = url.substring(url.lastIndexOf("/") + 1, url.lastIndexOf("."));
	}

		var arr = JSON.parse(localStorage.getItem("authArr"));
        //array함수로 기능 대체하고 버튼을 삭제함(버튼을 사용하는 프로그램은 오류 발생 가능)
        // 버튼 숨김으로 하면 소스 편집하여 강제처리가능으로 위험
        if (arr) {
	        const foundMenu = arr[0][menuUrl];
	        if (foundMenu === 'Y') {
	        	//정상적인 처리가능
	        } else if (foundMenu === 'N') {
	        	//조회만 가능
	            $("[authchk]").remove();
	            return false;
	        } else {
	        	//권한이 없음
				location.href = connErrorUrl;
	            return false;
	        }
        } else {
//        	console.error('권한정보가 없습니다.');
			location.href = connErrorUrl;
            return false;
        }
//	// select 회사코드 disable (감사용 임시코드)
//	$('select[data-kind="CO"]').prop("disabled", true);
    	return true;
}

// 버튼 컨펌
function confirmBefore(btnElem){
	return confirm("\'"+$(btnElem).text()+"\'하시겠습니까?");
}

// 거래처 코드 제거
function resetClntCd(){
	$('#clntCd_S').val("");
}

// 매출 거래처 코드 제거
function resetSellClntCd(){
	$('#sellClntCd_S').val("");
}

// 매입 거래처 코드 제거
function resetPchsClntCd(){
	$('#pchsClntCd_S').val("");
}

// 연관거래처 코드 제거
function resetlinkGrpClntCd(){
	$('#linkGrpClntCd_S').val("");
}

// 프로젝트 코드 제거
function resetPrjctCd(){
	$('#prjctCd_S').val("");
}

// 현장 코드 제거
function resetSiteCd(){
	$('#siteCd_S').val("");
}



// 함수 재귀호출을 이용한 저장가능한 자식노드가 없으면 트리 삭제 처리
// jstree 자식노드중에 isLeaf인 1인 자식인 없는 트리 삭제처리
// 파라메터 : 트리 인스턴스, nodeId, 최상위트리ID
function searchAndDelete(jstreeInstance, nodeId, topNode) {
	const node = jstreeInstance.get_node(nodeId)
    var children = node.children;
	if (!children) {
		jstreeInstance.delete_node(nodeId);
	} else {
	    if (children.length == 0) {
	    	if (node.original.isLeaf == 0) {
	    		jstreeInstance.delete_node(node.id);
	        	if (node.parent != topNode) {
	        		searchAndDelete(jstreeInstance, node.parent, topNode);
	    		}
	    	}
	    } else {
			// 자식노드로 재검색
			for (var i = children.length - 1; i >= 0; i--) {
				var childId = children[i];
				searchAndDelete(jstreeInstance, childId, topNode);
			}
	    }
	}
}

/**
 * input, textarea에 아래의 요소를 load 이벤트를 등록한다.
 * @param _form
 * @returns
 * readonly 작동안함.
 * oninput {
 	data-positive : 양수
 	data-number : 양수, 음수, 소수점
 	data-integer : 양수, 음수
 	data-money : 양수 comma
   }
   onkeyup {
    comma
   	data-maxlength : byte크기만큼 입력막기
   }
 * date, date="toDay"
 * */
function initLoadForm(_form){
	$.each($(_form+" textarea"), function (idx, elem) {
		if($(elem).is('[data-maxlength]') && $(elem).is('[readonly]') && $(elem).attr('readonly') == "readonly"){
			var data_maxlength = $(elem).attr('data-maxlength');
			if(!isEmpty(data_maxlength)){
				if(!isEmpty($(elem).val())){
					$(elem).val(dataMaxLength($(elem).val(),data_maxlength));
				}
				$(elem).on("keyup", function() {
					$(elem).val(dataMaxLength($(elem).val(),data_maxlength));
				});
			}
		}
	});

	$.each($(_form+"  input"), function (idx, elem) {
		var not_readonly = true;
		if($(elem).is('[readonly]') && $(elem).attr('readonly') == "readonly"){
			not_readonly = false;
		}
		if($(elem).is('[date]') && not_readonly){
			if(!isEmpty($(elem).val())){
				var val_date = $(elem).val();
				if(val_date.length == 8){
					val_date = val_date.replace(/(\d{4})(\d{2})(\d{2})/, '$1-$2-$3');
				}
				var set_date = new Date(val_date).format("yyyy-MM-dd");//날짜검사.
				$(elem).val(set_date);
				$(elem).datepicker({ //날짜팝업
					format : "yyyy-mm-dd",
					language : "ko",
					autoclose : true
				});
			}
			else {
				var set_date = $(elem).attr('date');//today
				if(isEmpty(set_date)){
					$(elem).datepicker({
						format : "yyyy-mm-dd",
						language : "ko",
						autoclose : true
					});
				}else {
					$(elem).datepicker({
						format : "yyyy-mm-dd",
						language : "ko",
						autoclose : true
					}).datepicker("setDate", set_date);
				}
			}
		}

		//data-maxlength
		if($(elem).is('[data-maxlength]')){
			var data_maxlength = $(elem).attr('data-maxlength');
			if(!isEmpty(data_maxlength)){
				if(!isEmpty($(elem).val())){
					$(elem).val(dataMaxLength($(elem).val(),data_maxlength));
				}
				if(not_readonly) {
					$(elem).on("keyup", function() {
						$(elem).val(dataMaxLength($(elem).val(),data_maxlength));
					});
				}
			}
		}

		if($(elem).is('[data-money]')){
			$(elem).css("text-align","right");
			if(!isEmpty($(elem).val())){
				$(elem).val($(elem).val().replace(/[^0-9]/g, "").replace(/\B(?=(\d{3})+(?!\d))/g, ","));
			}
			if(not_readonly) {
				$(elem).on("input", function() {
					$(elem).val($(elem).val().replace(/[^0-9]/g, "").replace(/\B(?=(\d{3})+(?!\d))/g, ","));
				});
				$(elem).on("focus", function() {
					$(elem).val($(elem).val().replace(/[^0-9]/g, "").replace(/\B(?=(\d{3})+(?!\d))/g, ","));
				});
				$(elem).on("blur", function() {
					$(elem).val($(elem).val().replace(/[^0-9]/g, "").replace(/\B(?=(\d{3})+(?!\d))/g, ","));
				});
			}
		}
		//data-positive
		else
		if($(elem).is('[data-positive]')){
			$(elem).css("text-align","right");
			if(!isEmpty($(elem).val())){
				$(elem).val(Number($(elem).val().replace(/[^0-9]/g, "")));
			}
			if(not_readonly) {
				$(elem).on("input", function() {
					$(elem).val($(elem).val().replace(/[^0-9]/g, ""));
				});
				$(elem).on("focus", function() {
					if(!isEmpty($(elem).val())){
						$(elem).val(Number($(elem).val().replace(/[^0-9]/g, "")));
					}
				});
				$(elem).on("blur", function() {
					if(!isEmpty($(elem).val())){
						$(elem).val(Number($(elem).val().replace(/[^0-9]/g, "")));
					}
				});
			}
		}
		//data-number
		else
		if($(elem).is('[data-number]') && $(elem).not('[comma]')){
			$(elem).css("text-align","right");
			if(!isEmpty($(elem).val())){
				$(elem).val(Number($(elem).val().replace(/[^-\.0-9]/g, "")));
			}
			if(not_readonly) {
				$(elem).on("input", function() {
					$(elem).val($(elem).val().replace(/[^-\.0-9]/g, "").replace(/^(-?)([0-9]*)(\.?)([^0-9]*)([0-9]*)([^0-9]*)/,"$1$2$3$5"));
				});
				$(elem).on("focus", function() {
					if(!isEmpty($(elem).val())){
						$(elem).val(Number($(elem).val().replace(/[^-\.0-9]/g, "")));
					}
				});
				$(elem).on("blur", function() {
					if(!isEmpty($(elem).val())){
						$(elem).val(Number($(elem).val().replace(/[^-\.0-9]/g, "")));
					}
				});
			}
		}
		//data-integer
		else
		if($(elem).is('[data-integer]')){
			$(elem).css("text-align","right");
			if(!isEmpty($(elem).val())){
				$(elem).val(Number($(elem).val().replace(/[^0-9-]/g, "")));
			}
			if(not_readonly) {
				$(elem).on("input", function() {
					$(elem).val($(elem).val().replace(/[^0-9-]/g, "").replace(/^(-?)([0-9]*)([^0-9]*)/g,"$1$2"));
				});
				$(elem).on("focus", function() {
					if(!isEmpty($(elem).val())){
						$(elem).val(Number($(elem).val().replace(/[^0-9-]/g, "")));
					}
				});
				$(elem).on("blur", function() {
					if(!isEmpty($(elem).val())){
						$(elem).val(Number($(elem).val().replace(/[^0-9-]/g, "")));
					}
				});
			}
		}

		if($(elem).is('[comma]') && $(elem).not('[data-money]')){
			$(elem).css("text-align","right");
			if(!isEmpty($(elem).val())){
				$(elem).val($(elem).val().replace(/\B(?=(\d{3})+(?!\d))/g, ","));
			}
			if($(elem).is('[data-number]') && not_readonly){
				$(elem).on("blur", function() {
					$(elem).val(addCommaStr(deleteCommaStr($(elem).val())));
				});
			}
			else if(not_readonly) {
				$(elem).on("blur", function() {
					$(elem).val($(elem).val().replace(/[^0-9]/g, "").replace(/\B(?=(\d{3})+(?!\d))/g, ","));
				});
			}
		}
	});
}

//byte 크기만큼 입력
function dataMaxLength(value , maxLength){
	if(isEmpty(value)) return "";
	var byte_length = getByteLength(value);
	if(byte_length > maxLength){
		var last_cut_value = value.substring(0,value.length-1);
		return dataMaxLength(last_cut_value , maxLength);
	}
	return value;
}

//row data
function getRowData(_list, rowIdx) {
	if(rowIdx < 0 || _list.length == 0) return null;
	return _list[rowIdx];
}

//getValue
function getValue(_list, rowIdx, column) {
	var data = getRowData(_list, rowIdx);
	if(data == null) return "";
	return data[column];
}

//Grid Data Null value __modified__ 활용
function initGridDataNullValue (_list , _columns, adColumnObj) {
	var adColumn = [];
	if(!isEmpty(adColumnObj) && Array.isArray(adColumnObj)) {
		adColumn = adColumnObj;
	}
	else if(!isEmpty(adColumnObj)){
		adColumn = adColumnObj.split(",");
    }
	$.each(_list, function(idx, obj){
		$.each(_columns, function(cidx, col){
			if(isEmpty(obj[col.key])){
				obj[col.key] = "";
			}
			for(var i=0; i<adColumn.length; i++){
				if(col.key == adColumn[i]){
					if(isEmpty(obj["__old__"+col.key])){
						obj["__old__"+col.key] = obj[col.key];
					}
				}
			}
		});
		if(isEmpty(obj["__modified__"])){
			obj["__modified__"] = false;
		}
	});
	return _list;
}

//값을 비교하여 이전데이타와 같으면 true return;
function isSameValue(_list, rowIdx, adColumnObj){
	var result = false;
	var adColumn = [];
	if(!isEmpty(adColumnObj) && Array.isArray(adColumnObj)) {
		adColumn = adColumnObj;
	}
	else if(!isEmpty(adColumnObj)){
		adColumn = adColumnObj.split(",");
    }
	var data = getRowData(_list, rowIdx);
	for(var i=0; i<adColumn.length; i++) {
		var col_id = adColumn[i];
		var old_col_id = "__old__"+col_id;
		if(data[col_id] != data[old_col_id]){
			return false;
		}
		else {
			result = true;
		}
	}
	return result;
}

//해당글자가 한글인지
function is_hangul_char(ch) {
	var c = ch.charCodeAt(0);
	if( 0x1100<=c && c<=0x11FF ) return true;
	if( 0x3130<=c && c<=0x318F ) return true;
	if( 0xAC00<=c && c<=0xD7A3 ) return true;
	return false;
}

//한글입력수
function get_hangul_length(text_val){
	if(isEmpty(text_val)) return 0;
    const text_len = text_val.length;

    let totalByte=0;
    for(let i=0; i<text_len; i++){
    	const each_char = text_val.charAt(i);
        const uni_char = escape(each_char);
        if(uni_char.length>4){
            totalByte += 1;
        }
    }
    return totalByte ;
}

//전체 byte수 오라클3byte 기준
function getByteLength(text_val){
	if(isEmpty(text_val)) return 0;
    const text_len = text_val.length;
    let totalByte=0;
    for(let i=0; i<text_len; i++){
    	const each_char = text_val.charAt(i);
        const uni_char = escape(each_char);
        if(uni_char.length>4){
        	// 한글 : 3Byte
            totalByte += 3;
        }else{
        	// 영문,숫자,특수문자 : 1Byte
            totalByte += 1;
        }
    }
    return totalByte ;
}

//값체크
function isEmpty(str){
	try {
		if(typeof str == "undefined" || str == null || (typeof str == "string" && (str+"") == "") ) {
			return true;
		}
		else {
			if(str) return false;
			else return true;
		}
	} catch (e) {
//		console.log("====isEmpty error>>",e);
		return true;
	}
}

/**
 * 화면 load 시 사용
 * @param _form
 * @param _data
 * @param _callback
 * @returns
 * 예1) loadFormData("#popForm", data.result);
 * 예2) loadFormData("#popForm", data.result, function(data){ $('#trnsDiv').trigger('change'); });
 */
function loadFormData(_form, _data, _callback) {
	$.each(_data, function(key, value) {
		if(!isEmpty(value)) {
			$(_form+" [name="+key+"]").val(value);
		}
	});
	initLoadForm(_form);
	if(!isEmpty(_callback)){ _callback(_data); }
}

/**
 * 화면 에서 검색 param return
 * @param _form
 * @param _pageNo
 * @param _recordCnt
 * @returns
 * 예1) var formData = getSearchParam("#popForm");
 * 예2) var paramObj = getSearchParam(".table_input", 1, 99999999);
 */
function getSearchParam(_form, _pageNo, _recordCnt){
	let resultParam = {};
	$.each($(_form+" input"), function (idx, elem) {
		var _id = $(elem).attr('id');
		if(!isEmpty(_id)){
			var _idrxIndex = _id.indexOf("_");
			if(_idrxIndex != -1) {
				var set_id = _id.substring(0,_idrxIndex);
				resultParam[set_id] = $(elem).val();
			}
			else {
				resultParam[_id] = $(elem).val();
			}
		}
	});
	$.each($(_form+" select"), function (idx, elem) {
		var _id = $(elem).attr('id');
		if(!isEmpty(_id)){
			var _idrxIndex = _id.indexOf("_");
			if(_idrxIndex != -1) {
				var set_id = _id.substring(0,_idrxIndex);
				resultParam[set_id] = $(elem).val();
			}
			else {
				resultParam[_id] = $(elem).val();
			}
		}
	});
	$.each($(_form+" textarea"), function (idx, elem) {
		var _id = $(elem).attr('id');
		if(!isEmpty(_id)){
			var _idrxIndex = _id.indexOf("_");
			if(_idrxIndex != -1) {
				var set_id = _id.substring(0,_idrxIndex);
				resultParam[set_id] = $(elem).val();
			}
			else {
				resultParam[_id] = $(elem).val();
			}
		}
	});
	if(!isEmpty(_pageNo)){
		resultParam["pageNo"] = _pageNo;
	}
	if(!isEmpty(_recordCnt)){
		resultParam["recordCnt"] = _recordCnt;
	}
	return resultParam;
}

//FormData 데이타에서 comma 제거
function getFormData(_form){
	var formData = new FormData($(_form)[0]);
	for (let key of formData.keys()) {
		var _input = $(_form+' [name="'+key+'"]');
		if(_input.is('[comma]') || _input.is('[data-money]') || _input.is('[money]')){
			var value = formData.get(key);
			if(!isEmpty(value)) {
				var setValue = value.replace(/,/g, "");
				formData.set(key,setValue);
			}
		}
	}
	return formData;
}
//Json 로 data 생성
function getSaveData(_form){
	let data = {};
	var formData = new FormData($(_form)[0]);
	for (let key of formData.keys()) {
		data[key] = formData.get(key);
	}

	setDeleteCommaFormData(_form, data);
	return data;
}
//Json 데이타에서 comma 제거
function setDeleteCommaFormData(_form, _data){
	$.each($(_form+"  input"), function (idx, elem) {
		//date , data-money
		if($(elem).is('[comma]') || $(elem).is('[data-money]') || $(elem).is('[money]')){
			var _name = $(elem).attr('name');
			if(!isEmpty(_name)) {
				var value = _data[_name];
				if(!isEmpty(value)) {
					_data[_name] = value.replace(/,/g, "");
				}
			}
		}
	});
}
//readonly, disabled
function setDisabledInput(_form , _status){
	$.each($(_form+" input"), function (idx, elem) {
		$(elem).prop("readonly", _status);
	});
	$.each($(_form+" textarea"), function (idx, elem) {
		$(elem).prop("readonly", _status);
		$(elem).addClass("form-control");
	});
	$.each($(_form+" select"), function (idx, elem) {
		$(elem).prop("readonly", _status);
		$(elem).prop("disabled", _status);
	});
}
//리스트 검색하여 일치한 Index return
function findIndexArray(_list, column, value, _startIndex, _endIndex) {
	var start_index = "0";
	var end_index = _list.length;
	if(!isEmpty(_startIndex)) start_index = ""+_startIndex;
	if(!isEmpty(_endIndex)) end_index = ""+_endIndex;

	var resultArray = [];
	if( _list.length > 0 ) {
        $.each($.extend({}, _list), function (idx, elem) {
        	if(Number(idx) >= Number(start_index)
        			&& Number(idx) <= Number(end_index)){
				if(elem[column] == value) {
					resultArray.push(idx);
				}
        	}
        });
	}
	return resultArray;
}

//내림차순
function ascSort(rArray){
	rArray.sort(function(a, b) {
		  return a - b;
	});
}

//오름차순
function descSort(rArray){
	rArray.sort(function(a, b) {
		  return b - a;
	});
}

//그리드 중복체크 중복된값 set ""
function gridOverLapCheckSetNull(gridObj, _column) {
	var _list = gridObj.getList();
	for(var idx=_list.length-2; idx >= 0; idx--){
		_list = gridObj.getList();
		var elem = _list[idx];
		var value = elem[_column];
		//var check_idx = _list.length - idx -2;
		if(!isEmpty(value)) {
			var idxArray = findIndexArray(_list, _column, value);
			if(idxArray.length > 1){
				var setIndex = idxArray[1];
				gridObj.setValue(setIndex, _column, "");
			}
		}
	}
}

//null체크 replace
function xreplace(obj,str1,str2) {
	if(isEmpty(obj)) return "";
	return obj.replace(str1,str2);
}

//null체크 trim
function trim(str) {
	if(isEmpty(str)) return "";
	return str.replace(/^\s+|\s+$/g,"");
}

//콤보데이타에서 text로 code return
function getOptionsCode(options,text_value) {
	for(var i=0; i<options.length; i++){
		var elem = options[i];
		if(elem.text == text_value){
			return elem.value;
		}
	}
	return "";
}

//콤보데이타에서code로 text return
function getOptionsText(options,code_value) {
	for(var i=0; i<options.length; i++){
		var elem = options[i];
		if(elem.value == code_value){
			return elem.text;
		}
	}
	return "";
}

//보이는 컬럼리스트
function getViewColumnKey(gridObj, notPushColumns){
	var viewColumnsKey = [];
	var notPushColumnsKey = [];
	if(!isEmpty(notPushColumns)) notPushColumnsKey = notPushColumns;
	var gridColumns = gridObj.colGroup;
	$.each(gridColumns, function (idx, elem) {
		var isNotPushColumns = true;
		for(var i=0; i<notPushColumnsKey.length; i++) {
			if(notPushColumnsKey[i] == elem.key){
				isNotPushColumns = false;
				break;
			}
		}
		if(isNotPushColumns){
			viewColumnsKey.push(elem.key);
		}
	});
	return viewColumnsKey;
}

//edit 컬럼리스트
function getEditorColumnKey(gridObj, notPushColumns){
	var editorColumnsKey = [];
	var notPushColumnsKey = [];
	if(!isEmpty(notPushColumns)) notPushColumnsKey = notPushColumns;
	var gridColumns = gridObj.colGroup;
	$.each(gridColumns, function (idx, elem) {
		var isNotPushColumns = true;
		for(var i=0; i<notPushColumnsKey.length; i++) {
			if(notPushColumnsKey[i] == elem.key){
				isNotPushColumns = false;
				break;
			}
		}
		if(!isEmpty(elem.editor) && isNotPushColumns){
			editorColumnsKey.push(elem.key);
		}
	});
	return editorColumnsKey;
}

//해당 TreeGrid 의 __children__ 제거 , 이중배열제거, 저장가능 데이타로 변경한다.
function deleteChildren(_list){
	$.each(_list, function (idx, elem) {
		delete elem.__children__;
	});
	return _list;
}

//현재데이타로 계층관계의 Index를 return 한다.
//사용예) var lowIndexArray = findLowerArray(bom_Arr, "id_value"); //pid,id 계층관계 컬럼으로 사용시 생략
//사용예) var lowIndexArray = findLowerArray(bom_Arr, "lowerCd","upperCd","lowerCd"); //upperCd,lowerCd 를 계층관계 컬럼으로 사용시
findLowerArray = function(_list, _lowerCd, _upperCol, _lowerCol) {
	var upperCol = "pid";
	var lowerCol = "id";
	if(!isEmpty(_upperCol)) upperCol = _upperCol;
	if(!isEmpty(_lowerCol)) lowerCol = _lowerCol;
	var resultArray = [];
	selecLowerIndex(_list ,resultArray , _lowerCd, upperCol, lowerCol);
	return resultArray;
}

//하위계층을 찾아 Index를 rArray 에 저장
selecLowerIndex = function(_list, rArray, value, _upperCol, _lowerCol) {
	if( _list.length > 0 ) {
        $.each($.extend({}, _list), function (idx, elem) {
        	var isIdx = true;
        	for(var i=0; i<rArray.length; i++) {
        		if(idx == rArray[i]) {
        			isIdx = false;
        			break;
        		}
        	}
        	var upperCd = elem[_upperCol];
        	var lowerCd = elem[_lowerCol];
			if(elem[_upperCol] == value) {
				if(isIdx) rArray.push(idx);
				selecLowerIndex(_list, rArray, lowerCd, _upperCol, _lowerCol);//재귀메소드
			}
        });
	}
}

//array codeKind filter
function getFilterDataKind(_list, _value) {
	const resultData = _list.filter(function(element){
		return _value == element.codeKind;
	});
	return resultData;
}

/** 그리드 콤보에서 사용
 * 예) SM0101M01.html 참조
 *  var comboGridOptions = [];  //그리드 콤보 사용시 필수
 *  function fetchCurrencyData() {
 *  setComboGridOptions("ORDRGDIV10,ORDRGDIV20");
 *  var options1 = getGridOptions(comboGridOptions, "ORDRGDIV10");
 *  var options2 = getGridOptions(comboGridOptions, "ORDRGDIV20");
*/
function setComboGridOptions(codeKind){
	var paramObj = {};
	paramObj.codeKindList = codeKind;
	postAjaxSync("/admin/cm/cm05/selectComboCodeList", paramObj, null, function(data) {
		comboGridOptions = data.resultList;
	});
}

//화면에 있는 콤보를 한번의 트랜잭션으로 조회한다. comboKindString
function setComboKindOptions(selectArr) {
	try {
		var codeKind = "";
		$.each(selectArr, function(idx, elem) {
			var kindVal = $(elem).data('kind');
			if(isEmpty(codeKind) || codeKind.indexOf(kindVal) == -1) {
				if(isEmpty(codeKind)) codeKind += kindVal;
				else codeKind += ","+kindVal;
			}
		});
		var paramObj = {};
		if(!isEmpty(codeKind)) paramObj.codeKindList = codeKind;
		if(!isEmpty(codeKind)){
			postAjaxSync("/admin/cm/cm05/selectComboCodeList", paramObj, null, function(data) {
				setSelectOptions(selectArr, data.resultList);
			});
		}
	} catch (e) {
		return setCommonSelect(selectArr);
	}
}

/**
 * 메인화면에서 전체 Code를 한번의 트랜잭션으로 조회하며 코드조회목록을 재사용한다.
 * @param $("#main_area select[data-kind]")
 * @returns
 * 기존 setCommonSelect: select의 숫자만큼 트랜잭션 개선 => setComboOptions 전체 select 를 한번의 트랜잭션으로 처리
 * 재사용 조건: 코드조회목록을 재사용 하려면 아래의 변수 2개가 선언되어있어야 한다.
 * var comboDataList = []; //메인화면에 선언되어 있을경우 메인화면에 조회된 콤보데이타를 재사용한다.
 * var comboKindString = "CO,ITEMLIST,ORDRGDIV20,ORDRGDIV10,GOODSDIV";
 * 처리방식
 * 1. comboDataList가 메인화면에 선언되어있다면 재사용하여 사용된다.
 * 2. comboDataList가 전역변수에 없다면 setComboKindOptions(전체 Code를 한번의 트랜잭션으로 조회) 연결 =>에러시 기존 setCommonSelect 연결
 */
function setComboOptions(selectArr) {
	var isComboData = false;
	try {
		if(comboDataList){
			isComboData = true;
		}
	} catch (e) {}
	var isComboKind = false;
	try {
		if(comboKindString){
			isComboKind = true;
		}
	} catch (e) {}

	if(!isComboData) return setComboKindOptions(selectArr);

	var codeKind = "";
	var codeKindChange = false;
	if(isComboKind){//comboKindString 있다면
		codeKind = comboKindString;
		$.each(selectArr, function(idx, elem) {
			var kindVal = $(elem).data('kind');
			if(isEmpty(codeKind) || codeKind.indexOf(kindVal) == -1) {
				if(isEmpty(codeKind)) codeKind += kindVal;
				else codeKind += ","+kindVal;
			}
		});
		if(isEmpty(codeKind)) {
			codeKindChange = true;
			comboKindString = codeKind;
		}
	} else {
		$.each(selectArr, function(idx, elem) {
			var kindVal = $(elem).data('kind');
			if(isEmpty(codeKind) || codeKind.indexOf(kindVal) == -1) {
				if(isEmpty(codeKind)) codeKind += kindVal;
				else codeKind += ","+kindVal;
			}
		});
	}
	var paramObj = {};
	if(!isEmpty(codeKind)) paramObj.codeKindList = codeKind;

	if(isEmpty(comboDataList) || comboDataList.length == 0 || codeKindChange){
		postAjaxSync("/admin/cm/cm05/selectComboCodeList", paramObj, null, function(data) {
			comboDataList = data.resultList;
			setSelectOptions(selectArr, data.resultList);
		});//postAjaxSync
	}
	else {
		setSelectOptions(selectArr, comboDataList);
	}
}

//화면의 select 변경
function setSelectOptions(_selectArr, _comboList) {
	$.each(_selectArr, function(idx, elem) {
		var optionHtml = '';
		var codeKind = $(elem).data('kind');
		var codeList = getSelectData(_comboList, codeKind);
		$.each(codeList, function (index, item){
			optionHtml += '<option value="'+item.codeId+'">';
			optionHtml += item.codeNm;
			optionHtml += '</option>';
		});
		$(elem).append(optionHtml);
	});
}

//데이타 copy and codeKind로 filter gridCombo return
function getGridOptions(_comboList, _kind){
	let copyList = JSON.parse(JSON.stringify(_comboList));
	let resultList = getFilterDataKind(copyList,_kind);
	var resultData = [];
	$.each(resultList, function(idx, elem) {
		var options = {value:elem.codeId,  text:elem.codeNm};
		resultData.push(options);
	});
	return resultData;
}

//데이타 copy and codeKind로 filter
function getSelectData(_comboList, _kind){
	let copyList = JSON.parse(JSON.stringify(_comboList));
	let resultList = getFilterDataKind(copyList,_kind);
	return resultList;
}

//엑셀 데이타를 그리드 데이타로 return; /user/sm/sm01/uploadExcelFile 사용시 Excel 데이타를 그리드 데이타로 변환.
function getGridExcelData(columnsKey, dataList){
	var resultData = [];
		$.each($.extend({}, dataList), function (idx, elem) {
			if(idx != "0")
			{
	 			var data ={};
	 			for(var i=0; i<columnsKey.length; i++){
	 				var colKey = columnsKey[i];
	 				var value = elem["key"+(i+1)];
	 				data[colKey] = value;
	 			}
	 			resultData.push(data);
			}
	});
	return resultData;
}

//---------------------------------------------------------------------------------
//그리드 엑셀 export 작업용
//메인화면 스크립트 삽입 필요
//<script src="https://unpkg.com/exceljs/dist/exceljs.min.js"></script>
//format --> 엑셀문서는 자동으로  엑셀문서이름_yyyymmdd.xlsx로 생성됨
//exportJSONToExcel(json Data, 헤더 정의 자료, 엑셀문서이름);
//
//	function jsonToExcel (grid) {
// 		const targetJson = grid.target.getList();
// 		const targetHeader = grid.target.columns;
// 		exportJSONToExcel(targetJson, targetHeader, '프로젝트이슈');
// 	}
//---------------------------------------------------------------------------------
function exportJSONToExcel (_excelJsonData, _excelHeader, _excelFileName = 'excel', _hiddenField = false, _footSumConfig = null) {
	if (!_excelJsonData) {
		customAlert('엑셀로 변환할 자료가 없습니다.')
		return false;
	}
//	let _excelJsonData = _grid.target.getList();
//	let _excelHeader = _grid.target.columns;
	// 엑셀 워크북 생성
	let workbook = new ExcelJS.Workbook();
	// Excel 워크시트명은 31자를 초과할 수 없으며 \ * ? : / [ ] 문자를 사용할 수 없습니다.
	let worksheetName = (_excelFileName + "Sheet1")
		.replace(/[\\*?:/\[\]]/g, "_")
		.substring(0, 31);
	let worksheet = workbook.addWorksheet(worksheetName || "Sheet1");

	// 헤더 스타일 설정
	const headerFill = {
		type: "pattern",
		pattern: "solid",
		fgColor: { argb: "C0C0C0" } // 그레이 색상
	};

	const headerFont = {
		name: '나눔고딕',
		size: 10,
		bold: true,
		color: { argb: "000000" } // 검은색 글자
	};

	/*
	 * thick: 굵은 선
	 * medium: 중간 두께의 선
	 * thin:  얇은 선
	 * dotted: 점선
	 * dashDot: 대시-점선
	 * dashDotDot: 대시-점-점선
	 * slantDashDot: 사선 대시-점선
	 */
	const headerBorder = {
		top: { style: "thin" },
		bottom: { style: "thin" },
		left: { style: "thin" },
		right: { style: "thin" }
	};
	const headerAlignment = {
		horizontal: "center", // 가운데 정렬
		vertical: "middle",
		wrapText: true // 헤더 라벨의 \r\n/\n 줄바꿈이 한 줄로 뭉쳐 보이지 않도록 줄바꿈 표시
	};
	const dataFont = {
		name: '나눔고딕',
		size: 10
	};
	// 헤더 셀 생성
	let outFieldArr = [];
	let outCellNo = 0;
	let lastRow = 0;
	$.each(_excelHeader, function(i, header) {
		if (!_excelHeader[i].hidden || _hiddenField) {
		    outCellNo += 1;
		    outFieldArr.push(_excelHeader[i].key);
		    let cell = worksheet.getCell(1, outCellNo);
		    cell.value = _excelHeader[i].label;
		    cell.fill = headerFill;
		    cell.font = headerFont;
		    cell.border = headerBorder;
		    cell.alignment = headerAlignment;
		    //셀폭은 기본 그리드 헤드 넓이를 기준으로 70% 크기로 셀폭을 조정하고 이후 각 컬럼 자료를 전환하면서 문자길이에 따라 조정합니다.
		    let cellWidth = typeof _excelHeader[i].width === 'number' ? _excelHeader[i].width / 7 : 10;
		    worksheet.getColumn(outCellNo).width =  Math.min(cellWidth, 10);
		}
	});
	// 헤더 라벨에 줄바꿈(\r\n/\n)이 들어간 경우 기본 행높이로는 둘째 줄이 가려지므로 여유 있게 키운다.
	worksheet.getRow(1).height = 30;

	// 데이터 삽입
	for (let row = 0; row < _excelJsonData.length; row++) {
		let key = Object.keys(_excelJsonData[row]);
		var data = _excelJsonData[row];

		$.each(outFieldArr, function(col, cellKey) {
			let cell = worksheet.getCell(row + 2, col + 1);
			let number = data[cellKey];
			let lcCellKey = (typeof cellKey === 'string') ? cellKey.toLowerCase() : cellKey.toString();
			//숫자 필드는 숫자형 자료로 전환합니다.
			if (
				lcCellKey.indexOf('qty') !== -1 ||
				lcCellKey.indexOf('amt') !== -1 ||
				lcCellKey.indexOf('seq') !== -1 ||
				lcCellKey.indexOf('upr') !== -1 ||
				lcCellKey.indexOf('rate') !== -1 ||
				lcCellKey.indexOf('cost') !== -1 ||
				lcCellKey.indexOf('size') !== -1 ||
				lcCellKey.indexOf('pct') !== -1 ||
				lcCellKey.indexOf('mh') !== -1 ||
				lcCellKey.indexOf('md') !== -1
			) {
				if (typeof number === 'string' && /^\d+(\.\d+)?$/.test(number.replace(/,/g,''))) {
				    number = parseFloat(number.replace(/,/g,''));
				}

			}

			// 특정 코드 처리: ISSSTS01 = 빨간 ●, ISSSTS02 = 녹색 ●
			if (number == 'ISSSTS01' || number == "REQST01") {
				cell.value = '●';
				cell.font = { ...dataFont, color: { argb: 'FF0000' } }; // 빨간색
			} else if (number === 'ISSSTS03' || number == 'REQST03') {
				cell.value = '●';
				cell.font = { ...dataFont, color: { argb: '0000FF' } }; // 파란색
			} else if (number === 'ISSSTS02' || number == 'REQST02') {
				cell.value = '●';
//				cell.font = { ...dataFont, color: { argb: '008000' } }; // 녹색
				cell.font = { ...dataFont, color: { argb: '808080' } }; // 회색
			} else {
				cell.value = number;
			    cell.font = dataFont;
			}


			if (typeof number === 'number') {
				// 소숫점 이하 존재 여부 판단
				if (Number.isInteger(number)) {
					cell.numFmt = '#,##0'; // 정수: 천단위 콤마
				} else {
					// 소숫점 자릿수에 따라 동적으로 서식 설정 (최대 소숫점 3자리까지 예시)
					const decimalPlaces = number.toString().split('.')[1]?.length || 0;
					cell.numFmt = '#,##0.' + '0'.repeat(decimalPlaces); // 예: #,##0.00
				}
				cell.alignment = { horizontal: 'right', vertical: 'middle', wrapText: true }; // 숫자: 오른쪽 정렬 + 줄바꿈
			} else {
				cell.alignment = { horizontal: 'left', vertical: 'middle', wrapText: true }; // 문자열: 왼쪽 정렬 + 줄바꿈
			}

			cell.border = headerBorder;
			// 셀 폭 조정 (가장 긴 줄 기준)
			const getMaxLineLength = (value) => {
				if (value === null || value === undefined) return 0;
				if (typeof value !== 'string') return value.toString().length;
				return value.split(/\r?\n/).reduce((max, line) => Math.max(max, line.length), 0);
			};


			//셀폭은 기본 그리드 헤드 넓이를 기준으로 70% 크기의 셀폭을 최소 길이로 하고 컬럼 문자길이에 따라 조정합니다.
			var cellValue = (cell.value !== undefined && cell.value !== null) ? cell.value.toString() : '';
			let maxLineLength = getMaxLineLength(cellValue);
			maxLineLength = maxLineLength > 60 ? 60 : maxLineLength;
			const curWidth = worksheet.getColumn(col + 1).width;
			worksheet.getColumn(col + 1).width = Math.max(curWidth, maxLineLength * 1.0);
		});

		lastRow = row + 2;
	}

	//Sum row 색성  ????필요할까?
//	lastRow += 1
//	let cell = worksheet.getCell(lastRow, 1);
//	cell.value = '합계'
//	cell.alignment = { horizontal: 'center' }; // 오른쪽 정렬
//	worksheet.mergeCells(lastRow , 1, lastRow, 4);
//
//	let cell = worksheet.getCell(lastRow, 7);
//	cell.value = { formula: 'SUM(A1:D1)' };

	// ===================== (추가) footSum → 마지막 행 생성 =====================
	const sumCells = normalizeFootSumConfig(_footSumConfig);
	if (sumCells && sumCells.length > 0) {
	    const totalCols = outFieldArr.length;     // 엑셀 내보내는 실제 열 개수
	    let col = 1;                              // 1-based column index
	    let sumRowIdx = (lastRow || 1) + 1;       // 데이터 다음 줄(데이터 없으면 헤더 다음)

	    // 합계 행 스타일
	    const sumFill = { type: "pattern", pattern: "solid", fgColor: { argb: "EEEEEE" } };
	    const sumFont = { name: '나눔고딕', size: 10, bold: true, color: { argb: "000000" } };
	    const sumBorder = { top:{style:"thin"}, bottom:{style:"thin"}, left:{style:"thin"}, right:{style:"thin"} };

	    sumCells.forEach(cellInfo => {
	        if (col > totalCols) return; // 남은 열 없음

	        const span = Math.min(cellInfo.colspan || 1, totalCols - col + 1);
	        const cell = worksheet.getCell(sumRowIdx, col);

	        // 값 계산/설정
	        let raw = '';
	        if (cellInfo.key && (cellInfo.collector || '').toLowerCase() === 'sum') {
	            const val = sumOfKey(_excelJsonData, cellInfo.key);
	            raw = val; // 숫자
	            cell.value = val;



				if (typeof val === 'number') {
					// 소숫점 이하 존재 여부 판단
					if (Number.isInteger(val)) {
						cell.numFmt = '#,##0'; // 정수: 천단위 콤마
					} else {
						cell.numFmt = '#,##0.00';  // 항상 소수점 둘째 자리까지 고정
					}
					cell.alignment = { horizontal: 'right', vertical: 'middle', wrapText: true }; // 숫자: 오른쪽 정렬 + 줄바꿈
				} else {
					cell.alignment = { horizontal: 'left', vertical: 'middle', wrapText: true }; // 문자열: 왼쪽 정렬 + 줄바꿈
				}
	        } else {
	            raw = (cellInfo.label || '');
	            cell.value = raw;
	            let align = cellInfo.align || 'left';
	            if (/총계|합계|계/i.test(raw)) align = 'center';
	            cell.alignment = { horizontal: align, vertical: 'middle' };
	        }

	        // 병합
	        if (span > 1) {
	            worksheet.mergeCells(sumRowIdx, col, sumRowIdx, col + span - 1);
	        }

	        // 스타일(병합 영역 포함)
	        for (let c = col; c < col + span; c++) {
	            const cCell = worksheet.getCell(sumRowIdx, c);
	            cCell.fill = sumFill;
	            cCell.font = sumFont;
	            cCell.border = sumBorder;
	        }

	        col += span;
	    });

	    lastRow = sumRowIdx;
	}
	// ===================== (추가 끝) ==========================================

	// 파일 저장
	workbook.xlsx.writeBuffer().then(function(buffer) {
		let blob = new Blob([buffer], { type: "application/octet-stream" });
		let dt = moment(new Date()).format('YYYYMMDD');
		let excelFileName = _excelFileName + '_' + dt + '.xlsx';
		if (window.navigator.msSaveBlob) {
			// IE 10+
			window.navigator.msSaveBlob(blob, excelFileName);
		} else {
			let link = document.createElement("a");
			link.href = window.URL.createObjectURL(blob);
			link.download = excelFileName;
			link.click();
		}
	});
}

// footSum 설정을 단일 배열[{label?, key?, collector?, formatter?, align?, colspan}]로 정규화
function normalizeFootSumConfig(_footSumConfig) {
  if (!_footSumConfig) return null;

  // 형식 A: [ [ {...}, {...} ] ]
  if (Array.isArray(_footSumConfig) && Array.isArray(_footSumConfig[0])) {
    return _footSumConfig[0].map(c => ({
      label: c.label || '',
      key: c.key,
      collector: c.collector,
      formatter: c.formatter,
      align: c.align || 'center',
      colspan: Math.max(parseInt(c.colspan || 1, 10), 1)
    }));
  }

  // 형식 B: { rows: [ { cols: [ {...} ] } ] }
  if (_footSumConfig.rows && Array.isArray(_footSumConfig.rows) &&
      _footSumConfig.rows[0] && Array.isArray(_footSumConfig.rows[0].cols)) {
    return _footSumConfig.rows[0].cols.map(c => ({
      label: (c.label === '&nbsp;' ? '' : (c.label || '')),
      key: c.key,
      collector: c.collector,
      formatter: c.formatter,
      align: c.align || 'center',
      colspan: Math.max(parseInt(c.colspan || 1, 10), 1)
    }));
  }

  return null;
}

// 숫자 합계 계산(문자열 숫자, 콤마 포함 케이스 허용)
function sumOfKey(rows, key) {
  let s = 0;
  for (const r of rows) {
    let v = r[key];
    if (v === null || v === undefined || v === '') continue;
    if (typeof v === 'string') v = v.replace(/,/g, '');
    const num = Number(v);
    if (!Number.isNaN(num)) s += num;
  }
  return s;
}

//********************************************************
// 월마감 체크
//    파라메터 :
//       chkValue : 체크일자 (년월일)
//       chkType  : 'D'- 삭제
//       coCd     : 회사코드
//********************************************************
function monthCloseChk(chkValue, chkType, coCd = jwt.coCd){

	if(chkValue === '' || chkValue== undefined) return false;
	if(!chkType){
		chkType = "";
	}

	var url = window.location.href;
	var menuUrl = url.substring(url.lastIndexOf("/") + 1, url.lastIndexOf("."));
	var rtnVal    = "N";
	var rtnHolVal = "N";
	var rtnDate   = "";
	var sysDate   = "";
	var workDay   = "";
	var actionType = "";
	var resultList = [];
//	var coCd = jwt.coCd;

	chkValue = chkValue.replace(/\-/g, '');

	if(chkType === 'D' || chkType === 'C' || chkType === 'U' ){
		actionType = chkType;
	}else{
		actionType = modalStack.last().paramObj.actionType;
	}

	var paramObj = {};
	paramObj.coCd = coCd;
	paramObj.menuUrl = menuUrl;
	paramObj.actionType = actionType;
	paramObj.chkValue = chkValue;

	//console.log(paramObj);
	postAjaxSync("/admin/cm/cm05/selectMonthCloseChk", paramObj, null, function(data) {

		rtnVal = data.rtnVal;
		rtnHolVal= data.rtnHolVal;
		rtnDate= data.rtnDate;
		sysDate = data.sysDate;
		workDay= data.workDay;
		resultList = data.resultList;
	});//postAjaxSync

	if(typeof rtnVal == "undefined" || rtnVal == null) return false;
	if(rtnHolVal === 'Y'){	//발주, 요인별 발주 및 출장요청, WBS이슈관리
		rtnDate = calculateHoliday(sysDate, workDay);

		rtnDate = rtnDate.YMD;
		rtnDate = rtnDate.replace(/\-/g, '');
		rtnDate = parseFloat(rtnDate);
		chkValue = parseFloat(chkValue);

		if(rtnDate - chkValue > 0){
//			$("#actionBtn").hide();
			if(actionType === 'C') customAlert('마감된 일자입니다. ' + rtnDate + '일 이전은 데이터를 등록할 수가 없습니다.');
			if(actionType === 'D') customAlert('마감된 일자입니다. ' + rtnDate + '일 이전은 삭제할 수가 없습니다.');
//			if(actionType === 'U') setDisabledInputDate(true);
			if(actionType === 'U') customAlert('마감된 일자입니다. ' + rtnDate + '일 이전은 수정할 수가 없습니다.');
			return false;
		}else{
//			$("#actionBtn").show();
//			if(actionType === 'U') setDisabledInputDate(false);
			authChk();
			return true;
		}

	}else{
		if (rtnVal === 'Y') {  //마감완료
//			$("#actionOrdrsBtn").hide();
//			$("#actionBtn").hide();
			if(actionType === 'C') customAlert('마감된 일자입니다. ' + rtnDate + '일 이전은 데이터를 등록할 수가 없습니다.');
			if(actionType === 'D') customAlert('마감된 일자입니다. ' + rtnDate + '일 이전은 삭제할 수가 없습니다.');
//			if(actionType === 'U') setDisabledInputDate(true);
			if(actionType === 'U') customAlert('마감된 일자입니다. ' + rtnDate + '일 이전은 수정할 수가 없습니다.');
			return false;
		}else{
//			$("#actionOrdrsBtn").show();
//			$("#actionBtn").show();
//			if(actionType === 'U') setDisabledInputDate(false);
			authChk();
			return true;
		}
	}
	return true;
}

//checked date disabled
function setDisabledInputDate(_status){
	$.each($('.popup_area input[date]'), function(idx, elem) {
		$(elem).prop("disabled", _status);
	});
}

//매입마감일자 체크(마감일자 이전 여부 true return)
function inCloseChk(chkValue){

	if(chkValue === '') return;

	var url = window.location.href;
	var menuUrl = url.substring(url.lastIndexOf("/") + 1, url.lastIndexOf("."));
	var pchsCloseYn   = "";
	var coCd = jwt.coCd;

	chkValue = chkValue.replace(/\-/g, '');

	var paramObj = {};
	paramObj.coCd = coCd;
	paramObj.menuUrl = menuUrl;
	paramObj.chkValue = chkValue.replace(/\-/g, '');

	//console.log(paramObj);
	postAjaxSync("/admin/cm/cm05/selectMonthCloseChk", paramObj, null, function(data) {

		pchsCloseYn= data.pchsCloseYn;
	});//postAjaxSync

	if(typeof pchsCloseYn == "undefined" || pchsCloseYn == null) return;

	if (pchsCloseYn === 'Y') {
		return true;
	}else{
		return false;
	}
	return false;
}

/**
 * Open Progress
 * @param progress bar 호출할 함수
 */
openProgress = function(boolean){
	if(boolean){
		let path = window.location.pathname;
		let message = "<div><img src='/static/img/progress.gif'/> <font size='5' color='blue'> 실행중 기다려 주십시요.</font></div>";
		if (path.includes('/static/mobile')) {
			message = "<div style='white-space: nowrap;'><img src='/static/img/progress.gif'/> <font size='2' color='blue'> 실행중 기다려 주십시요.</font></div>";
		}
		$.blockUI.defaults.overlayCSS.opacity = 0.1;
		$.blockUI({
			message: message,
			css: {
				backgroundColor: 'rgba(0,0,0,0.0)',
				color: '#000000',
				border: '0px solid #a00'
			}
		});
	}else{
		$.unblockUI();
	}
};



function kakaoSendReal(talkJson, talkParam, param) {
	let talkDeJson = JSON.parse(talkJson);
	let sendCnt = 0;
	if (jwt.serverType =='prod' || jwt.kakaoSend == 'true') {	//KAKAO-SEND 설정은 application.yml에 설정됨, 운영모드와 kakaoSend :true일때만  카카오톡 발송처리함. 아닌경우 이력만 남김
		//알림톡
		$.ajax({
		    type: "POST",
		    url: "https://talkapi.lgcns.com/request/kakao.json",
		    contentType: "application/json; charset=utf-8",
		    data: talkJson,
	      beforeSend: function (xhr) {
	          xhr.setRequestHeader("authToken", talkParam.authToken);
	          xhr.setRequestHeader("serverName", talkParam.serverName);
	          xhr.setRequestHeader("paymentType", talkParam.paymentType);
	      },
		    async: false,
		    success: function(data){
	//	    	console.log('status:' + data.status);
		    	let err = data.status;
		    	if( err.indexOf("ERR") > -1 || err.indexOf("KKO")> -1 ) {
		    		let errorMsg = err;
		    		let find = kakaoErr.find(e => e.codeId === err);
		    		if( typeof(find) != "undefined" ) {
						if( typeof(find.codeNm) != "undefined" ) {
				    		errorMsg = find.codeNm;
						}
		    		}
			    	insertKakaoMessage(err, talkDeJson, param);
		    		customAlert("오류코드: ["+param.nameTo+" Hp."+ talkDeJson.mobile + "] "+data.status+"\r\n\r\n" + errorMsg+"로 메세지 전송 실패하였습니다.");
		    	} else if( data.status == "OK" ) {
		    		//customAlert("알림톡 정상 발송되었습니다.");
		    		sendCnt++;
			    	insertKakaoMessage(err, talkDeJson, param);
		    	}
		    },
	      error: function (data) {
	      	insertKakaoMessage(data.status, talkDeJson, param);
	//      	console.log('---ajax error---');
	      }
		});
	//	console.log('---success---' + sendCnt);
		return sendCnt;
	} else { //운영모드에서만 카카오톡 발송처리함.  이력만 남김
		sendCnt++;
    	insertKakaoMessage('OK', talkDeJson, param);
		return sendCnt;
	}
}

// 결재완료/보완요청 알림톡(템플릿 10009 '업무확인요청Ver0.2') 공용 발송.
// 호출: sendTodoFinal (commApproval.js, commApprovalMobile.js) → PC/모바일 WB2001P01 과 동일 함수를 사용한다.
// 제목·본문 변수는 buildKakaoTodoTexts, 앱/웹 링크 값은 buildKakaoApprovalLink, 버튼 payload 는 buildKakaoTodoButtons 에서만 만든다.

// 알림톡 웹링크 호스트(https:// 제외). 운영(jwt.serverType == 'prod')은 gbs, 그 외(테스트)는 ai.
// 서버 설정 gbs.mobile.base-url(application.yml=ai, application-prod.yml=gbs)과 같은 기준이다. 변경 시 이 함수만 고친다.
function kakaoApprovalHost() {
	return (typeof jwt !== 'undefined' && jwt && jwt.serverType == 'prod') ? "gbs.gunyangitt.co.kr" : "ai.gunyangitt.co.kr";
}
// 10009 전용 발송 본문 템플릿 구분(TB_BM17M01.TMPLAT_DIV, 공통코드 TMPLATDIV). 기존 TMPLATDIV05(구 결재완료 본문)는 다른 화면이 계속 쓰므로 건드리지 않는다.
// 공통코드 관리에 이 코드를 등록하고, 알림톡템플릿관리(BM1701)에 10009 본문(카카오 템플릿 원문과 동일)을 등록해야 한다.
var KAKAO_TODO_TMPLAT_DIV = "TMPLATDIV06";
// 결재구분(todoDiv2CodeId) → approvalLink.html 업무 키. 서버 approvalLink 화이트리스트와 동일해야 한다.
var KAKAO_APPROVAL_GO_BY_DIV2 = {
	TODODIV2300: "PM07",
	TODODIV2410: "PM08",
	TODODIV2420: "PM08",
	TODODIV2190: "PM5101",
	TODODIV2191: "PM5101",
	TODODIV2200: "PM5102",
	TODODIV2201: "PM5102",
	TODODIV2020: "QM0101",
	TODODIV2030: "QM0102",
	TODODIV2060: "WB24",
	TODODIV2090: "WB24",
	SV01: "SV01"
};

function buildKakaoTodoTexts(param, sendObj, userNm) {
	let title = "[" + param.todoDiv2CodeNm + " " + param.todoNo + "]";
	if (title.length > 50) {
		title = title.substring(0, 49);
	}
	title += " " + param.sanctnDiv2;

	const bigo = (param?.bigo ?? '').trim();
	let confirmCnts;
	let titleSuffix;
	if (sendObj.todoCfOpn) {
		if (bigo) {
			confirmCnts = `[${userNm} 보완요청 결재보류 코멘트: ${sendObj.todoCfOpn}]\n보류 확인`;
			titleSuffix = " 보류 보완";
		} else {
			confirmCnts = `[${userNm} 완료 코멘트: ${sendObj.todoCfOpn}]\n결재 확인`;
			titleSuffix = " 확인";
		}
	} else {
		confirmCnts = `[${userNm} ${param.sanctnDiv2} 완료 확인`;
		titleSuffix = "";
	}
	// 템플릿 타이틀은 '#{title} 요청' 이므로 title 변수에는 ' 요청' 을 뺀 값을 넣고, 발송 제목은 최종 문자열을 쓴다.
	const titleVar = title + titleSuffix;
	const talkTitle = titleVar + " 요청";
	const bussinessCnts = `${(sendObj?.todoTitl ?? '').toString().trim()} ${(param?.cnts ?? '').toString().trim()}`.trim();
	return {
		talkTitle: talkTitle,
		vars: {
			title: titleVar,
			cnts: talkTitle,
			todoCodeNm: bussinessCnts,
			bussinessCnts: bussinessCnts,
			ordrgMngNm: sendObj.name,
			rcvNm: sendObj.name,
			sanctnDiv2: confirmCnts,
			confirmCnts: confirmCnts,
			sendDt: sendObj.sendDt
		}
	};
}

// 문서별 링크 값 생성(서버 호출 없음). 반환: go(앱링크 값), webUrl(웹링크 값, https:// 제외)
// - 매핑·번호 검증 통과: go = "업무&reqNo=문서번호", webUrl = host/static/mobile/index.html?go=업무&reqNo=문서번호
// - 매핑 불가 또는 번호 형식 불량: go = "HOME"(앱은 무시하고 앱만 열림), webUrl = host/static/mobile/index.html(폴백)
function buildKakaoApprovalLink(todoDiv2CodeId, todoNo) {
	const go = KAKAO_APPROVAL_GO_BY_DIV2[todoDiv2CodeId];
	if (go && /^[A-Za-z0-9_-]+$/.test(todoNo || '')) {
		return {
			go: go + "&reqNo=" + todoNo,
			webUrl: kakaoApprovalHost() + "/static/mobile/index.html?go=" + go + "&reqNo=" + todoNo
		};
	}
	return {
		go: "HOME",
		webUrl: kakaoApprovalHost() + "/static/mobile/index.html"
	};
}

// 버튼 payload 조립. 업체(LG CNS talkapi) 규격은 미확인: 주석 예시 구조(name/type/url_pc/url_mobile)를 따르고, AL 은 scheme_android/scheme_ios 사용.
function buildKakaoTodoButtons(link) {
	return [
		{ name: "통합시스템 바로가기", type: "WL", url_mobile: "https://" + link.webUrl, url_pc: "https://" + link.webUrl },
		{ name: "건양ERP 결재하기", type: "AL", scheme_android: "gbserp://approval?go=" + link.go, scheme_ios: "gbserp://approval?go=" + link.go }
	];
}

function commKaKaoSendTodo(param) {
	//알림톡 API헤더 정보
	let talkParam = {
		authToken: "e/eDfZOFCsrBqadaECQ0+g==",
		serverName: "gyitt2400",
		paymentType: "P",
	};
	let talkBody = {
		service: "2310086157",		//서비스번호
		template: "10009",			//템플릿관리화면 템플릿ID
	};
	let sendCnt = 0;

	// 호출자(sendTodoFinal)는 구 구분(TMPLATDIV05)을 넘기지만, 10009 는 전용 본문 템플릿을 읽는다(발송 이력에도 새 구분이 남도록 param 에 반영).
	param.tmplatDiv = KAKAO_TODO_TMPLAT_DIV;
	postAjaxSync("/user/bm/bm18/selectMaxMessageIdTodoCompleted", param, null, function (data) {
		if (!(data && data.resultList && data.resultList.length == 1)) {
			return;
		}
		if (data.resultList[0].maxMessageId == "") {
			alert("알림톡 발송을 위한 messageId 생성에 실패 했습니다.");
			return;
		}
		let sendObj = data.resultList[0];	//결재완료 통보대상자 정보

		let mobile = sendObj.telNo;			//수신인 휴대전화번호
		if (mobile == "" || mobile == null) {
			return;
		}
		let message = sendObj.messageDesc;	//발송될 내용 template (DB TB_BM17M01, TMPLAT_DIV = KAKAO_TODO_TMPLAT_DIV)
		if (message == "" || message == null) {
			console.warn("알림톡 발송 본문 템플릿이 없습니다: TMPLAT_DIV=" + KAKAO_TODO_TMPLAT_DIV + " (공통코드 TMPLATDIV 등록, 알림톡템플릿관리 BM1701 등록 확인)");
			return;
		}

		// 제목·변수는 원래 param.cnts(업무 원문)를 읽은 뒤 조립해야 하므로 param 변경보다 먼저 호출한다.
		let texts = buildKakaoTodoTexts(param, sendObj, jwt.userNm);
		param.rcvId = sendObj.todoId;
		param.rcvNm = sendObj.name;
		param.nameTo = sendObj.name;
		param.sendDt = sendObj.sendDt;
		param.mobile = sendObj.telNo;
		param.bussinessCnts = texts.vars.bussinessCnts;
		param.cnts = texts.vars.cnts;
		param.confirmCnts = texts.vars.confirmCnts;
		param.endDt = new Date().format('yyyy-MM-dd HH:mm');

		// 신/구 변수명을 함께 채워 DB 템플릿이 어느 쪽을 써도 치환되게 한다. sanctnDiv2 는 param 이 아닌 복사본에만 덮어쓴다.
		let vars = Object.assign({}, param, texts.vars);
		Array.from(message.matchAll(/\{(.*?)\}/g), match => match[1]).forEach(compKey => {
			if (compKey && vars[compKey] !== undefined) {
				message = message.replaceAll(`#{${compKey}}`, vars[compKey]);
			}
		});

		talkBody.messageId = sendObj.maxMessageId;	//고객사에서 관리하는 메시지No
		talkBody.mobile = mobile;
		talkBody.title = texts.talkTitle;
		talkBody.message = message;
		talkBody.buttons = buildKakaoTodoButtons(buildKakaoApprovalLink(param.todoDiv2CodeId, param.todoNo));

		let talkJson = JSON.stringify(talkBody);
		sendCnt = kakaoSendReal(talkJson, talkParam, param);
	});
	return sendCnt;
}

//알림톡전송로크
function insertKakaoMessage(dStatus, talkDeJson, param){
	var formData = {
			 "mssageId": talkDeJson.messageId
			, "rcvId": param.rcvId
			, "rcvNm": param.rcvNm
			, "clntCd": param.clntCd
			, "tmplatDiv": param.tmplatDiv
			, "sendgStatus": dStatus
			, "title": talkDeJson.title
			, "mssage": talkDeJson.message
			, "mobile": talkDeJson.mobile
			, "nameTo": param.nameTo
			, "creatId": jwt.userId
			, "creatPgm": param.creatPgm
			, "todoNo": param.todoNo
			, "todoDiv2CodeId": param.todoDiv2CodeId
	};
	postAjax("/user/bm/bm18/insertKakaoMessage", formData, null, function(data) {
		//customAlert(data.resultMessage);// 결과 메시지를 alert으로 출력
			if (data.resultCode == 200) {							//  요청이 성공(200)한 경우, gridViewPop.setData(0)를 호출하여 그리드 뷰를 업데이트하고,
//				console.log('--알림톡 로그 정상 저장--');
			} else {
//				console.log('--알림톡 로그 정상 저장 오류--');
			}
	});
}


//프로젝트코드 멀티셀렉트용
//multi select 항목 자동 생성
function multiPrjctSelectHtml (_arrList, elem, _type=0) {
	let optionHtml = '';
	$.each(_arrList, function (index, item){
		if (item?.code == undefined) {
			optionHtml += '<option value="">없음(전체)</option>'
		} else {
			optionHtml += '<option value="'+item.code+'">';
			optionHtml += item.name;
			optionHtml += '</option>\n';
		};
	});
	$(elem).empty()
	$(elem).append(optionHtml);
	if (_type==0)	$(elem).multiselect('rebuild');
}



//그리드 높이 화면사이즈에 맞게 조정
function gridHeightResize(_grid, _minusHeight) {
 	let virtualHeight = $('body').height();
    let tagHeight = virtualHeight - _minusHeight;
    _grid.target.setHeight(tagHeight);
}


function gPasIntChk (value) {
	const cvtValue = parseInt(deleteCommaStr(value));
	return isNaN(cvtValue) ? 0 : cvtValue;
}

function gPasFloatChk (value) {
	const cvtValue = parseFloat(deleteCommaStr(value));
	return isNaN(cvtValue) ? 0 : cvtValue;
}


//이미지뷰 팝업
function imageViewPopup(_coCd, _fileKey, _filename, fileList = []) {

	var paramObj = {
			"fileKey" 	: _fileKey,
			"fileName" 	: _filename,
			"fileList"  : fileList,
			"coCd"      : _coCd,
		};
	openThirdModal("/static/html/cmn/modal/attachImageView.html", $('body').width()-40, $('body').height()-50, _filename, paramObj, function(data) {
	});
}




//백엔드에서 해당 구매내역에 대한 거래처의 문제현황을 검색해오기
//메세지 뿌리기
// 파라메터 구성
//     1. 업무구분 코드(type) : 'M':구매  ,  'S':영업,   'D': 설계,   'P':생산
//     2. 거래처코드 (vendCd) : 구매처, 협력사 또는 고객사
//     3. 구매인경우 자재목록(list) : 구매 아이템 내역을 포함하는  list 구매는 가공업체인 경우만 문제 관리 메세지 표시
//
// 영업인 경우 업체정보만 있음
// 설계인경우에도 업체 정보만 있음
function toastMsg(type, vendCd, list={}) { //theme : default, primary, success, info, warning, danger
	let oemChecking = false;
	let param = { vendCd 		: vendCd,
				selectType 	: 'OEM'
				};
	if (type == 'M') oemChecking = list.some(item => item.oemDivTxt === '가공품'); //구매팀 제외조건 적용.  가공품인경우만 문제내역 표시
	if (type == 'O') {	//외주관리에서 Call 하는것
		oemChecking = true;
		param.selectType = 'OEM';
	}
//	if (type == 'S') oemChecking = 영업팀 고객사 제외 조건 작성;
//	if (type == 'D') oemChecking = 연구소 협력사 제외 조건 작성;
//	if (type == 'P') oemChecking = 생산팀 협력사 제외 조건 작성;
	if (!oemChecking) return false;

	postAjax("/user/wb/wb24/selectVendProblemList", param, null, function(data) {
		let problemList = data.vendProblem;
		if (problemList.length > 0) {	//최근문제 5개에 대한 내용만 추출하기
			const problemMsg = problemList.slice(0, 5).map(item => '[' + item.creatDttm + ':' + item.subCdNm + '] '+  item.issSj).join('\n');
			const message = problemList[0].vendNm + ' 최근 문제 5건 내역\n' + problemMsg;
			try {
				toast.push({msg: message, theme: 'danger'}
				, function () {
//		            console.log(this);
		        });
			} catch (error) {
//				console.error('toast push 중 오류 발생:', error);
			}
		}
	});
}


function toastConfirm(type, vendCd, list={}) { //theme : default, primary, success, info, warning, danger
	let oemChecking = list.some(item => item.oemDivTxt === '가공품');
	if (!oemChecking) return false;

	const param = {
					vendCd 		: vendCd,
					selectType 	: 'OEM'
				};
	postAjax("/user/wb/wb24/selectVendProblemList", param, null, function(data) {
		let problemList = data.vendProblem;
		if (problemList.length > 0) {	//최근문제 5개에 대한 내용만 추출하기
			const problemMsg = problemList.slice(0, 5).map(item => '[' + item.creatDttm + ':' + item.subCdNm + '] '+  item.issSj).join('\n');
			const message = problemList[0].vendNm + ' 최근 문제 5건 내역\n' + problemMsg;
			try {
				toast.confirm({msg: message, theme: 'danger'}
				, function () {
//		            console.log(this);
		        });
			} catch (error) {
//				console.error('toast push 중 오류 발생:', error);
			}
		}
	});
}


function openapi(prompt) {
	if ($('#'+prompt).is(':disabled') || $('#'+prompt).is('[readonly]') || $('#actionBtn').is(':hidden')) {
		$('#'+prompt).val($('#'+prompt).val().replace("\n자료 저장할 권한이 없습니다.","") + "\n자료 저장할 권한이 없습니다.");
		return false;
	}
	//chatGPT API Call	-->"aiType":"GPT"
	//ollama  API Call  --> "aiType":"OLLAMA"
	const paramObj = {
			 "aiType"		: "OLLAMA"
			,"originMsg"	: `원문: """${$('#'+prompt).val()}""" `
			,"prompt"		: `원문 문장을 최소 수정 원칙으로 오타/맞춤법/띄어쓰기만 바로잡고, 표현은 필요한 범위에서만 격식 있게 다듬어라.
			문장 구조/어휘 변경은 최소화하고, 추가 설명 금지. 출력은 수정본만 제시하라.`
	}
	postAjax("/user/bot/chatRtv", paramObj, null, function(data){
		try {
			if (data.chatgpt != undefined) {
				$('#'+prompt).val(data.chatgpt);
				txtareaHeightResize($('#'+prompt));
			} else {
				customAlert("AI실행 오류 발생!! 전산실 연락 바랍니다.\n"+ data.msg);
			}
		} catch {
			customAlert("AI실행 오류 발생!! 전산실 연락 바랍니다.\n"+ error.message);
			return false;
		} finally {
			// 종료 처리;
		}
	});

}

function disableFormAll(formId) {
	const $form = $('#' + formId);

	$form.find('input, select, textarea, button, a').each(function () {
		const $el = $(this);
		const tag = $el.prop('tagName');
		const type = $el.prop('type');

		if ($el.hasClass('close_btn') || $el.hasClass('report_btn')) {
			//닫기버튼은 무조건 활성화
			return false;
		} else {
			// 공통 스타일: 회색 배경
			$el.css({ 'background-color': '#e6e6e6'});
		}

		// input, textarea
		if (tag === 'INPUT' || tag === 'TEXTAREA') {
			$el.attr('readonly', true).removeAttr('onclick').off('click');
			// ax5picker 제거 (input_calendar)
			if ($el.hasClass('input_calendar')) {
				const ax5picker = $el.data('ax5picker');
				if (ax5picker) ax5picker.remove();
				$el.removeClass('input_calendar').datepicker('destroy');
			}
		}

		// select (기본)
		if (tag === 'SELECT') {
			$el.prop('disabled', true);
		}

		// checkbox, radio
		if (type === 'checkbox' || type === 'radio') {
			$el.on('click', function (e) { e.preventDefault(); });
		}

		// button
		if (tag === 'BUTTON') {
			$el.prop('disabled', true);
		}

		// ax5select (ax5select 대상은 별도 처리 필요)
		if ($el.hasClass('ax5select')) {
			const instance = $el.data('ax5select');
			if (instance) {
				instance.disable();
			}
		}

		// ax5picker / datepicker
		if ($el.hasClass('input-calendar') || $el.hasClass('datepicker')) {
			$el.attr('readonly', true).removeAttr('onclick').off('click');
		}

		// autocomplete (jQuery UI 등 커스텀일 경우 readonly 처리)
		if ($el.hasClass('ui-autocomplete-input')) {
			$el.attr('readonly', true);
		}

		// a 태그: 클릭 차단
		if (tag === 'A') {
			$el.removeAttr('onclick')
			.removeAttr('href')
			.off('click')
			.on('click', function (e) { e.preventDefault(); })  // 안전망
			.css({ 'pointer-events': 'none', 'opacity': 0.5 });

			}
	});
}

let isModalOpen = false;

function customAlert(message, appendMessage='') {
    if (isModalOpen) {
        console.log("이미 모달이 열려있습니다.");
        return;
    }

    isModalOpen = true;

    const modalHtml = `
        <div id="custom-alert-overlay">
            <div style="
                position: fixed;
                top: 50%;
                left: 50%;
                transform: translate(-50%, -50%);
                background: white;
                padding: 20px 30px;
                border: 2px solid #666;
                border-radius: 10px;
                box-shadow: 0 4px 15px rgba(0,0,0,0.3);
                z-index: 9999;
				min-width: 300px;
				max-width: 800px;
				width: fit-content;
                max-height: 90vh;
                font-size: 16px;
                text-align: center;
                display: flex;
                flex-direction: column;
            ">
                <div id="custom-alert-message" style="margin-bottom: 20px; font-size: 16px; color: #333; overflow-y: auto; max-height: 70vh; text-align: left; padding: 10px;"></div>
                <div>
                	<button onclick="closeCustomAlert()" style="padding: 7px 30px; cursor: pointer; font-weight: bold;">확인</button>
                </div>
            </div>
            <div style="
                position: fixed;
                top: 0;
                left: 0;
                width: 100%;
                height: 100%;
                background: rgba(0,0,0,0.4);
                z-index: 9998;
            "></div>
        </div>
    `;

    $('body').append(modalHtml);

    // \n을 <br>로 변환하고 출력
    let fullMessage = appendMessage == '' ? message : message + '<br>' + appendMessage;
    $('#custom-alert-message').html(fullMessage.replace(/\n/g, '<br>'));
}

function closeCustomAlert() {
    $('#custom-alert-overlay').remove();
    isModalOpen = false;
}

let isPromptOpen = false;

function customPrompt(message, defaultValue = '', appendMessage = '') {
    return new Promise((resolve, reject) => {
        if (isPromptOpen) {
            console.log("이미 입력 모달이 열려있습니다.");
            reject("already_open");
            return;
        }

        isPromptOpen = true;

        const modalHtml = `
            <div id="custom-prompt-overlay">
                <div style="
                    position: fixed;
                    top: 50%;
                    left: 50%;
                    transform: translate(-50%, -50%);
                    background: white;
                    padding: 20px 30px;
                    border: 2px solid #666;
                    border-radius: 10px;
                    box-shadow: 0 4px 15px rgba(0,0,0,0.3);
                    z-index: 9999;
                    max-width: 400px;
                    font-size: 16px;
                    text-align: center;
                ">
                    <div id="custom-prompt-message" style="margin-bottom: 15px; font-size: 16px; color: #333;"></div>
                    <input type="text" id="custom-prompt-input" value="${defaultValue}"
                           style="width: 90%; padding: 5px; margin-bottom: 20px; font-size: 14px; border: 1px solid #aaa; border-radius: 5px;" />
                    <div style="display:flex; justify-content: center; gap: 10px;">
                        <button id="custom-prompt-ok" style="padding: 5px 15px;">확인</button>
                        <button id="custom-prompt-cancel" style="padding: 5px 15px;">취소</button>
                    </div>
                </div>
                <div style="
                    position: fixed;
                    top: 0;
                    left: 0;
                    width: 100%;
                    height: 100%;
                    background: rgba(0,0,0,0.4);
                    z-index: 9998;
                "></div>
            </div>
        `;

        $('body').append(modalHtml);

        // 메시지 세팅
        let fullMessage = appendMessage === '' ? message : message + '<br>' + appendMessage;
        $('#custom-prompt-message').html(fullMessage.replace(/\n/g, '<br>'));

        // 확인 이벤트
        $('#custom-prompt-ok').on('click', function () {
            const value = $('#custom-prompt-input').val();
            closeCustomPrompt();
            resolve({ status: "ok", value: value });
        });

        // 취소 이벤트
        $('#custom-prompt-cancel').on('click', function () {
            closeCustomPrompt();
            resolve({ status: "cancel", value: null }); // 취소 시 null 반환
        });

        // Enter/ESC 키 지원
        $('#custom-prompt-input').focus().on('keydown', function (e) {
            if (e.key === 'Enter') {
                $('#custom-prompt-ok').click();
            } else if (e.key === 'Escape') {
                $('#custom-prompt-cancel').click();
            }
        });
    });
}

function closeCustomPrompt() {
    $('#custom-prompt-overlay').remove();
    isPromptOpen = false;
}


// 다양한 입력(Y/N, 1/0, true/false, "on"/"off", 빈값)을 일괄 정규화
function toBool(v){
  if (v === true || v === 1) return true;
  if (typeof v === 'string') {
    const s = v.trim().toLowerCase();
    return s === 'y' || s === '1' || s === 'true' || s === 'on';
  }
  return false;
}

/**
 * 권한코드 생성기
 * @param {object} p - { fileList, fileUp, fileDown, fileMove, fileDelete }
 * @param {boolean} spaced - true면 "L U D M X" (가독성↑), false면 "LRDMX"
 */
function buildPermCode(p, spaced = false) {
  const L = toBool(p.fileList)   ? 'L' : '-';
  const U = toBool(p.fileUp)     ? 'U' : '-';
  const D = toBool(p.fileDown)   ? 'D' : '-';
  const M = toBool(p.fileMove)   ? 'M' : '-';   // 입력 없으면 기본 false
  const X = toBool(p.fileDelete) ? 'X' : '-';

  const raw = [L, U, D, M, X].join('');
  return spaced ? raw.split('').join(' ') : raw;
}

// ax5core, ax5grid 로딩 후, grid 설정 전에 실행
(function () {
    if (!window.ax5 || !ax5.util || !ax5.util.stopEvent) {
        console.warn("ax5.util.stopEvent not found, skip patch.");
        return;
    }

    var origStopEvent = ax5.util.stopEvent;

    ax5.util.stopEvent = function (e) {
        try {
            // cancelable=false 이거나, 이벤트 객체 이상하면 그냥 넘김
            if (!e || e.cancelable === false) {
                // 그래도 버블링만 막고 싶으면 stopPropagation 정도만
                if (e && e.stopPropagation) {
                    e.stopPropagation();
                }
                return;
            }
        } catch (err) {
            // 예외 나면 원래 함수에 넘김
        }
        return origStopEvent.call(this, e);
    };

    console.log("ax5.util.stopEvent patched for passive/cancelable issue.");
})();

function fileUpload ($form) {

	var formData = new FormData($form[0]);
	formData.append("userId", jwt.userId);

	//---------------------------------------------------------------
	//-------itemarr  --첨부화일 처리를 위한 부분 시작
	//---------------------------------------------------------------

	formData.append("comonCd", treeModule.getFileNodeId());
	var fileUploadArr = [];
	var tempArr = [];
	var totalFileSize = 0; // 첨부파일 사이즈 처리용 변수

	tempArr = treeModule.getFileArr();
	$.each(tempArr, function(idx, obj) {
		if (obj.fileKey == 0) {
			formData.append("files", obj.file);

			// 파일 사이즈 단위 누적 (바이트 단위)
			if (obj.file && obj.file.size) {
				totalFileSize += obj.file.size;
			}

			var cloneObj = $.extend({}, obj);
			cloneObj.file = '';
			fileUploadArr.push(cloneObj);
		}
	});

	// 첨부파일 자료 용량이 yml 설정값(max-file-size) 이상인 경우 경고 후 중지
	if (totalFileSize > 0) {
		var MAX_SIZE = 200 * 1024 * 1024; // Default fallback
		postAjaxSync("/admin/cm/cm08/getMaxFileSize", null, null, function(data) {
			if (data.resultCode == 200 && data.maxFileSize) {
				var mbStr = data.maxFileSize.toUpperCase().replace("MB", "").replace("GB", "").trim();
				var mbInt = parseInt(mbStr, 10);
				if (!isNaN(mbInt)) {
					if(data.maxFileSize.toUpperCase().indexOf("GB") > -1) {
						mbInt = mbInt * 1024;
					}
					MAX_SIZE = mbInt * 1024 * 1024;
				}
			}
		});

		if (totalFileSize >= MAX_SIZE) {
			var limitMb = Math.round(MAX_SIZE / (1024 * 1024));
			var attachMb = Math.round(totalFileSize / (1024 * 1024));
			alert("첨부파일 자료 용량이 많습니다. 한도:" + limitMb + "MB < 첨부:" + attachMb + "MB\n분리해서 UPload하세요!");
			return false;
		}
	}

	if (fileUploadArr.length === 0 && treeModule.getDeleteFileArr().length === 0) {
		customAlert("첨부/삭제할 파일이 없습니다.");
		return false;
	}

	formData.append("uploadFileArr", JSON.stringify(fileUploadArr));
	formData.append("deleteFileArr", JSON.stringify(treeModule.getDeleteFileArr()));
	//---------------------------------------------------------------
	//--첨부화일 처리를 위한 부분 끝
	//---------------------------------------------------------------

	filePostAjax("/admin/cm/cm08/fileUpload", formData, function(data) {
		if (data.resultCode == 200) {
			modalStack.close();
		} else {
			customAlert(data.resultMessage);
		}
	});
}
//
///* Global Chat Toast Notification */
//(function() {
//    // Force Custom Toast CSS
//    var customToastStyle = document.createElement('style');
//    customToastStyle.innerHTML = `
//        #global-chat-notification {
//            position: fixed;
//            bottom: 20px;
//            right: 20px;
//            width: 320px;
//            background: rgba(255, 255, 255, 0.95);
//            border-left: 5px solid #1d4ed8;
//            box-shadow: 0 4px 15px rgba(0,0,0,0.2);
//            border-radius: 4px;
//            z-index: 2147483647;
//            display: none;
//            font-family: 'IBM Plex Sans', sans-serif;
//            overflow: hidden;
//            animation: slideInUp 0.3s ease-out;
//        }
//        @keyframes slideInUp {
//            from { transform: translateY(100%); opacity: 0; }
//            to { transform: translateY(0); opacity: 1; }
//        }
//        #global-chat-notification .gcn-header {
//            padding: 10px 15px;
//            background: #f1f5f9;
//            color: #334155;
//            font-weight: 600;
//            font-size: 14px;
//            display: flex;
//            justify-content: space-between;
//            align-items: center;
//            border-bottom: 1px solid #e2e8f0;
//        }
//        #global-chat-notification .gcn-body {
//            padding: 0;
//            max-height: 400px;
//            overflow-y: auto;
//        }
//        #global-chat-notification .gcn-message {
//            padding: 12px 15px;
//            border-bottom: 1px dashed #e2e8f0;
//            cursor: pointer;
//            transition: background 0.2s;
//            font-size: 13px;
//            color: #1e293b;
//            line-height: 1.5;
//        }
//        #global-chat-notification .gcn-message:last-child {
//            border-bottom: none;
//        }
//        #global-chat-notification .gcn-message:hover {
//            background: #f8fafc;
//        }
//        #global-chat-notification .gcn-message strong {
//            color: #0f172a;
//            display: block;
//            margin-bottom: 2px;
//        }
//        #global-chat-notification .gcn-close {
//            cursor: pointer;
//            color: #94a3b8;
//            font-size: 16px;
//        }
//        #global-chat-notification .gcn-close:hover {
//            color: #ef4444;
//        }
//    `;
//    document.head.appendChild(customToastStyle);
//
//    // 1. Check if we are on a page that handles its own chat (Chat Rooms)
//    // CHAT01M01 (List) and CHAT02M01 (Room)
//    var path = window.location.pathname.toUpperCase();
//
//    // If on Chat Room (CHAT02M01), do NOT run global toast logic (Room handles it)
//    if (path.indexOf("CHAT02M01") > -1) {
//        return;
//    }
//
//    // 2. Ensure jwt/userId is available
//    if (typeof jwt === 'undefined' || !jwt || !jwt.userId) {
//        return;
//    }
//
//    // 3. Dynamic loading
//    function loadScript(src, callback) {
//        var script = document.createElement('script');
//        script.src = src;
//        script.onload = callback;
//        document.head.appendChild(script);
//    }
//
//    function initGlobalChat() {
//        if (typeof SockJS === 'undefined' || typeof Stomp === 'undefined') {
//            loadScript('/static/js/websocket/sockjs.min.js', function() {
//                loadScript('/static/js/websocket/stomp.min.js', function() {
//                    connectGlobalChat();
//                });
//            });
//        } else {
//            connectGlobalChat();
//        }
//    }
//
//    var globalStompClient = null;
//
//    function connectGlobalChat() {
//        var socket = new SockJS('/ws-chat');
//        globalStompClient = Stomp.over(socket);
//        globalStompClient.debug = null;
//
//        globalStompClient.connect({}, function(frame) {
//            globalStompClient.subscribe('/topic/chat-list/' + jwt.userId, function(message) {
//                try {
//                    var payload = JSON.parse(message.body);
//                    handleGlobalChatMessage(payload);
//                } catch (e) {
//                    // console.error(e);
//                }
//            });
//        }, function(error) {
//             setTimeout(connectGlobalChat, 10000);
//        });
//    }
//
//    function handleGlobalChatMessage(payload) {
//        // 1. Check if user is currently in the specific chat room via SessionStorage
//        try {
//            var storedParams = sessionStorage.getItem("chatParams");
//            if (storedParams) {
//                var currentChat = JSON.parse(storedParams);
//                if (currentChat.roomId && String(currentChat.roomId) === String(payload.roomId)) {
//                    return;
//                }
//            }
//        } catch(e) {}
//
//        var urlParams = new URLSearchParams(window.location.search);
//        var urlRoomId = urlParams.get("roomId");
//        if (urlRoomId && String(urlRoomId) === String(payload.roomId)) {
//            return;
//        }
//
//        // 2. De-duplication: prevent processing same message multiple times
//        var msgId = payload.messageId;
//        var now = new Date().getTime();
//        var lastId = localStorage.getItem("global_chat_last_msg_id");
//        var lastTime = localStorage.getItem("global_chat_last_time");
//        if (lastId === String(msgId) && lastTime && (now - Number(lastTime) < 5000)) {
//            return;
//        }
//
//        localStorage.setItem("global_chat_last_msg_id", String(msgId));
//        localStorage.setItem("global_chat_last_time", String(now));
//
//        resolveGlobalToastData(payload, function(resolved) {
//            if (!resolved) return;
//            renderToast(resolved);
//        });
//    }
//
//    function resolveGlobalToastData(payload, callback) {
//        var senderName = payload && payload.senderName ? String(payload.senderName).trim() : "";
//        var content = payload && (payload.bodyPreview || payload.message || payload.body || payload.content) ? String(payload.bodyPreview || payload.message || payload.body || payload.content).trim() : "";
//        var sentAtVal = payload && (payload.sentAt || payload.timestamp) ? String(payload.sentAt || payload.timestamp).trim() : "";
//        var senderId = payload && (payload.senderUserId || payload.senderId) ? String(payload.senderUserId || payload.senderId).trim() : "";
//
//        if (jwt && jwt.userId && senderId && String(senderId) === String(jwt.userId)) {
//            callback(null);
//            return;
//        }
//
//        if (senderName && content) {
//            callback({
//                roomId: payload.roomId,
//                roomName: payload.roomName,
//                messageId: payload.messageId,
//                senderUserId: senderId,
//                senderName: senderName,
//                bodyPreview: content,
//                sentAt: sentAtVal
//            });
//            return;
//        }
//
//        var roomId = payload && payload.roomId ? payload.roomId : "";
//        var messageId = payload && payload.messageId ? payload.messageId : "";
//        if (!roomId || !messageId) {
//            callback(null);
//            return;
//        }
//
//        postAjax("/chat/selectChatToastInfo", { roomId: String(roomId), messageId: String(messageId) }, null, function (data) {
//            var info = data && data.result ? data.result : null;
//            var nm = info && info.senderName ? String(info.senderName).trim() : "";
//            var bd = info && info.bodyPreview ? String(info.bodyPreview).trim() : "";
//            var st = info && info.sentAt ? String(info.sentAt).trim() : "";
//            var sid = info && info.senderUserId ? String(info.senderUserId).trim() : senderId;
//            if (jwt && jwt.userId && sid && String(sid) === String(jwt.userId)) {
//                callback(null);
//                return;
//            }
//            if (!nm || !bd) {
//                callback(null);
//                return;
//            }
//            callback({
//                roomId: roomId,
//                roomName: payload.roomName,
//                messageId: messageId,
//                senderUserId: sid,
//                senderName: nm,
//                bodyPreview: bd,
//                sentAt: st
//            });
//        });
//    }
//
//    function renderToast(payload) {
//        var $toast = $('#global-chat-notification');
//        if ($toast.length === 0) {
//            $('body').append(`
//                <div id="global-chat-notification">
//                    <div class="gcn-header">
//                        <span><i class="fa fa-comment-dots" style="color:#1d4ed8; margin-right:5px;"></i> 새 메시지</span>
//                        <span class="gcn-close"><i class="fa fa-times"></i></span>
//                    </div>
//                    <div class="gcn-body"></div>
//                </div>
//            `);
//            $toast = $('#global-chat-notification');
//
//            $toast.find('.gcn-close').on('click', function() {
//                var currentMsgId = localStorage.getItem("global_chat_last_msg_id");
//                dismissGlobalToast(currentMsgId);
//            });
//        }
//
//        // Robust Data Extraction
//        var senderName = payload.senderName || payload.senderNm || payload.userNm || "";
//
//        // Fix Sender Check: backend sends 'senderUserId', not 'senderId' usually. Check both.
//        var pSenderId = payload.senderUserId || payload.senderId || "";
//        if (jwt && jwt.userId && String(pSenderId) === String(jwt.userId)) return;
//
//        var content = payload.message || payload.body || "";
//        if (typeof content !== 'string') content = String(content);
//        if (content.trim() === "") return;
//
//        var roomId = payload.roomId;
//        var roomName = payload.roomName || "Chat Room";
//        var sentAtVal = payload.sentAt || payload.timestamp;
//
//        var timeLabel = "";
//        if (sentAtVal) {
//             try {
//                 var d = new Date(sentAtVal);
//                 if (!isNaN(d.getTime())) {
//                     var today = new Date();
//                     if (d.toDateString() === today.toDateString()) {
//                         timeLabel = d.toLocaleTimeString('ko-KR', { hour: '2-digit', minute: '2-digit' });
//                     } else {
//                         timeLabel = d.toLocaleDateString('ko-KR', { month: '2-digit', day: '2-digit' }) + " " + d.toLocaleTimeString('ko-KR', { hour: '2-digit', minute: '2-digit' });
//                     }
//                 } else {
//                     timeLabel = sentAtVal;
//                 }
//             } catch(e) {
//                 timeLabel = sentAtVal;
//             }
//        } else {
//            timeLabel = new Date().toLocaleTimeString('ko-KR', { hour: '2-digit', minute: '2-digit' });
//        }
//
//        var safeRoomName = (roomName || "").replace(/"/g, "&quot;");
//        var safeRoomId = (roomId || "").replace(/"/g, "&quot;");
//
//        // Sanitize content for HTML display
//        var safeContent = content.replace(/</g, "&lt;").replace(/>/g, "&gt;");
//
//        var msgHtml = `
//            <div class="gcn-message" data-room-id="${safeRoomId}" data-room-name="${safeRoomName}" style="cursor:pointer;">
//                <div style="display:flex; justify-content:space-between; align-items:center;">
//                    <strong>${senderName}</strong>
//                    <span style="font-size: 11px; color: #64748b;">${timeLabel}</span>
//                </div>
//                <div style="font-size:13px; margin-top:2px; color: #334155;">
//                    ${safeContent.length > 30 ? safeContent.substring(0, 30) + '...' : safeContent}
//                </div>
//            </div>
//        `;
//
//        $toast.find('.gcn-body').empty().append(msgHtml);
//        $toast.show();
//
//        var bodyDiv = $toast.find('.gcn-body')[0];
//        try { bodyDiv.scrollTop = bodyDiv.scrollHeight; } catch(e){}
//
//        if (window.globalToastCloseTimer) {
//            clearTimeout(window.globalToastCloseTimer);
//            window.globalToastCloseTimer = null;
//        }
//    }
//
//    // Dismiss notification across all tabs
//    function dismissGlobalToast(messageId) {
//        var $toast = $('#global-chat-notification');
//        if ($toast.length > 0) {
//            $toast.fadeOut(300, function() {
//                $(this).find('.gcn-body').empty();
//            });
//        }
//        if (window.globalToastCloseTimer) {
//            clearTimeout(window.globalToastCloseTimer);
//            window.globalToastCloseTimer = null;
//        }
//
//        // Signal other tabs to dismiss
//        if (messageId) {
//            localStorage.setItem("global_chat_dismiss", JSON.stringify({
//                messageId: String(messageId),
//                timestamp: Date.now()
//            }));
//        }
//    }
//
//    // Listen for dismiss events from other tabs
//    window.addEventListener('storage', function(e) {
//        if (e.key === 'global_chat_dismiss' && e.newValue) {
//            try {
//                var dismissData = JSON.parse(e.newValue);
//                var currentMsgId = localStorage.getItem("global_chat_last_msg_id");
//                if (dismissData.messageId === currentMsgId) {
//                    dismissGlobalToast(null); // Don't re-trigger storage event
//                }
//            } catch(err) {}
//        }
//    });
//
//    // Auto-Close Logic on User Interaction
//    var interactHandler = function(e) {
//        var $toast = $('#global-chat-notification');
//        if ($toast.length === 0 || !$toast.is(':visible')) return;
//
//        if ($(e.target).closest('#global-chat-notification').length > 0) return;
//        if (window.globalToastCloseTimer) return;
//
//        window.globalToastCloseTimer = setTimeout(function() {
//             var currentMsgId = localStorage.getItem("global_chat_last_msg_id");
//             dismissGlobalToast(currentMsgId);
//        }, 3000);
//    };
//
//    $(document).on('mousedown keydown', interactHandler);
//
//    $(document).on('click', '.gcn-message', function(e) {
//        e.preventDefault();
//        e.stopPropagation();
//        var $target = $(this).closest('.gcn-message');
//        var roomId = $target.attr('data-room-id');
//        var roomName = $target.attr('data-room-name');
//
//        // Dismiss notification in all tabs when clicked
//        var currentMsgId = localStorage.getItem("global_chat_last_msg_id");
//        dismissGlobalToast(currentMsgId);
//
//        if (roomId) {
//            var chatParams = {
//                roomId: roomId,
//                roomName: roomName
//            };
//            sessionStorage.setItem("chatParams", JSON.stringify(chatParams));
//            window.location.href = "/static/html/chat/chat01/CHAT02M01.html";
//        }
//    });
//
//    $(document).ready(function() {
//        initGlobalChat();
//    });
//
//})();

// ===== Global Date Range Picker =====
window.DateRangePicker = (function(){
    var _mx = 0, _my = 0;
    $(document).on('mousemove.globalDRP', function(e){ _mx=e.clientX; _my=e.clientY; });

    var s = { startDt:null, endDt:null, minDt:null, maxDt:null, singleMode:false,
              inited:false, justOpened:false,
              onApply:null, onCancel:null, excludeSelectors:[] };

    var HTML =
        '<div id="globalDRP">' +
        '  <div class="drp-top"><span class="drp-title">날짜 선택</span><button class="drp-close" id="gDrpClose">&#x2715;</button></div>' +
        '  <div class="drp-bound-info" id="gDrpBoundInfo"></div>' +
        '  <div class="drp-body">' +
        '    <div class="drp-col"><div class="drp-col-label">시작일자</div><div id="gDrpStartCal"></div><div class="drp-sel-val" id="gDrpStartVal"></div></div>' +
        '    <div class="drp-col"><div class="drp-col-label">종료일자</div><div id="gDrpEndCal"></div><div class="drp-sel-val" id="gDrpEndVal"></div></div>' +
        '  </div>' +
        '  <div class="drp-footer"><button class="drp-btn-apply" id="gDrpApply">선택완료</button><button class="drp-btn-cancel" id="gDrpCancel">취소</button></div>' +
        '</div>';

    function fmtDate(d){
        if(!d || !(d instanceof Date) || isNaN(d.getTime())) return null;
        var m = d.getMonth()+1, day = d.getDate();
        return d.getFullYear() + '-' + (m<10?'0':'')+m + '-' + (day<10?'0':'')+day;
    }

    function ensureDOM(){
        if(!$('#globalDRP').length){ $('body').append(HTML); }
    }

    var _drpUpdating = false;

    function init(){
        if(s.inited) return;
        s.inited = true;

        $('#gDrpStartCal').datepicker({ format:'yyyy-mm-dd', language:'ko', todayHighlight:true })
            .on('changeDate', function(e){
                s.startDt = fmtDate(e.date);
                $('#gDrpStartVal').text(s.startDt||'');
                if(!_drpUpdating && s.startDt){
                    _drpUpdating = true;
                    // singleMode이거나 시작일이 기존 종료일보다 이후로 변경된 경우 종료일을 시작일과 동일하게 자동 변경
                    if(s.singleMode || (s.endDt && s.startDt > s.endDt)){
                        s.endDt = s.startDt;
                        $('#gDrpEndCal').datepicker('setDate', s.startDt);
                        $('#gDrpEndVal').text(s.endDt||'');
                    }
                    _drpUpdating = false;
                }
            });

        $('#gDrpEndCal').datepicker({ format:'yyyy-mm-dd', language:'ko', todayHighlight:true })
            .on('changeDate', function(e){
                s.endDt = fmtDate(e.date);
                $('#gDrpEndVal').text(s.endDt||'');
                if(!_drpUpdating && s.endDt){
                    _drpUpdating = true;
                    // singleMode이거나 종료일이 기존 시작일보다 이전으로 변경된 경우 시작일을 종료일과 동일하게 자동 변경
                    if(s.singleMode || (s.startDt && s.endDt < s.startDt)){
                        s.startDt = s.endDt;
                        $('#gDrpStartCal').datepicker('setDate', s.endDt);
                        $('#gDrpStartVal').text(s.startDt||'');
                    }
                    _drpUpdating = false;
                }
            });

        $('#gDrpApply').on('click', function(){
            if(!s.startDt){ alert('시작일자를 선택하세요.'); return; }
            if(!s.endDt){ alert('종료일자를 선택하세요.'); return; }
            if(s.endDt < s.startDt){ alert('종료일자가 시작일자보다 작을 수 없습니다.'); return; }
            if(s.minDt && s.startDt < s.minDt){ alert('시작일자는 계획 시작일자(' + s.minDt + ') 이전일 수 없습니다.'); return; }
            if(s.maxDt && s.endDt > s.maxDt){ alert('종료일자는 계획 종료일자(' + s.maxDt + ') 이후일 수 없습니다.'); return; }
            var cb = s.onApply;
            var sd = s.startDt, ed = s.endDt;
            var result = cb ? cb(sd, ed) : undefined;
            if(result !== false) hide();
        });

        $('#gDrpCancel, #gDrpClose').on('click', function(){ hide(); if(s.onCancel) s.onCancel(); });

        $(document).on('click.globalDRP', function(e){
            if(s.justOpened) return;
            if(!$('#globalDRP').is(':visible')) return;
            if($(e.target).closest('#globalDRP').length) return;
            var excluded = false;
            $.each(s.excludeSelectors, function(_, sel){
                if($(e.target).closest(sel).length){ excluded = true; return false; }
            });
            if(!excluded) hide();
        });

        $(document).on('keydown.globalDRP', function(e){
            if(!$('#globalDRP').is(':visible')) return;
            if(e.keyCode === 27 || e.key === 'Escape'){
                hide();
                if(s.onCancel) s.onCancel();
            }
        });
    }

    function hide(){
        $('#globalDRP').hide();
    }

    /**
     * Open the date range picker.
     * @param {Object} opts
     *   opts.startDt       {string}   initial start date (yyyy-mm-dd)
     *   opts.endDt         {string}   initial end date
     *   opts.minDt         {string}   minimum selectable date
     *   opts.maxDt         {string}   maximum selectable date
     *   opts.singleMode    {boolean}  if true, selecting start or end date syncs both calendars to the same date
     *   opts.px            {number}   left position (pixels); defaults to mouse X
     *   opts.py            {number}   top  position (pixels); defaults to mouse Y
     *   opts.onApply       {function} callback(startDt, endDt) on 선택완료
     *   opts.onCancel      {function} callback on cancel/close
     *   opts.excludeSelectors {Array} CSS selectors excluded from outside-click close
     */
    function open(opts){
        opts = opts || {};
        ensureDOM();
        init();

        s.startDt = opts.startDt || null;
        s.endDt   = opts.endDt   || null;
        s.minDt   = opts.minDt   || null;
        s.maxDt   = opts.maxDt   || null;
        s.singleMode = !!opts.singleMode || !!opts.isSingleMode;
        s.onApply  = opts.onApply  || null;
        s.onCancel = opts.onCancel || null;
        s.excludeSelectors = opts.excludeSelectors || [];

        // 라벨 및 타이틀 커스텀 설정
        $('#globalDRP .drp-title').text(opts.title || '날짜 선택');
        $('#globalDRP .drp-col-label').eq(0).text(opts.startLabel || '시작일자');
        $('#globalDRP .drp-col-label').eq(1).text(opts.endLabel || '종료일자');

        // min/max date constraints on pickers
        $('#gDrpStartCal').datepicker('setStartDate', s.minDt || -Infinity);
        $('#gDrpStartCal').datepicker('setEndDate',   s.maxDt || Infinity);
        $('#gDrpEndCal').datepicker('setStartDate',   s.minDt || -Infinity);
        $('#gDrpEndCal').datepicker('setEndDate',     s.maxDt || Infinity);

        // set initial dates
        if(s.startDt){ $('#gDrpStartCal').datepicker('setDate', s.startDt); }
        else { $('#gDrpStartCal').datepicker('clearDates'); }
        $('#gDrpStartVal').text(s.startDt||'');

        if(s.endDt){ $('#gDrpEndCal').datepicker('setDate', s.endDt); }
        else { $('#gDrpEndCal').datepicker('clearDates'); }
        $('#gDrpEndVal').text(s.endDt||'');

        // bound info label
        if(s.minDt || s.maxDt){
            $('#gDrpBoundInfo').text('선택 가능 범위: ' + (s.minDt||'') + ' ~ ' + (s.maxDt||'')).css({color: 'red', fontWeight: 'bold'}).show();
        } else {
            $('#gDrpBoundInfo').hide();
        }

        var $p = $('#globalDRP');
        if($p.parent()[0] !== document.body){ $('body').append($p); }
        $p.show();

        var px = (opts.px !== undefined) ? opts.px : _mx;
        var py = (opts.py !== undefined) ? opts.py : _my;
        var pw = $p.outerWidth()||540, ph = $p.outerHeight()||320;
        var ww = $(window).width(), wh = $(window).height();
        $p.css({ left: Math.min(px, ww-pw-10), top: Math.min(py+8, wh-ph-10) });

        s.justOpened = true;
        setTimeout(function(){ s.justOpened = false; }, 200);
    }

    return { open:open, hide:hide };
})();
// ===== Global Date Range Picker End =====

// ===== Global Single Date Picker =====
window.SingleDatePicker = (function(){
    var _mx = 0, _my = 0;
    $(document).on('mousemove.globalSDP', function(e){ _mx=e.clientX; _my=e.clientY; });

    var s = { date:null, allowClear:false, inited:false, justOpened:false, onApply:null, onCancel:null, excludeSelectors:[] };

    var HTML =
        '<div id="globalSDP">' +
        '  <div class="drp-top"><span class="drp-title">날짜 선택</span><button class="drp-close" id="gSdpClose">&#x2715;</button></div>' +
        '  <div class="drp-body" style="justify-content:center;">' +
        '    <div class="drp-col"><div id="gSdpCal"></div><div class="drp-sel-val" id="gSdpVal"></div></div>' +
        '  </div>' +
        '  <div class="drp-footer">' +
        '    <button class="drp-btn-apply" id="gSdpApply">선택완료</button>' +
        '    <button class="drp-btn-cancel" id="gSdpClear" style="display:none;">선택해제</button>' +
        '    <button class="drp-btn-cancel" id="gSdpCancel">취소</button>' +
        '  </div>' +
        '</div>';

    function fmtDate(d){
        if(!d || !(d instanceof Date) || isNaN(d.getTime())) return null;
        var m = d.getMonth()+1, day = d.getDate();
        return d.getFullYear() + '-' + (m<10?'0':'')+m + '-' + (day<10?'0':'')+day;
    }

    function ensureDOM(){
        if(!$('#globalSDP').length){ $('body').append(HTML); }
    }

    function init(){
        if(s.inited) return;
        s.inited = true;

        $('#gSdpCal').datepicker({ format:'yyyy-mm-dd', language:'ko', todayHighlight:true })
            .on('changeDate', function(e){ s.date = fmtDate(e.date); $('#gSdpVal').text(s.date||''); });

        $('#gSdpApply').on('click', function(){
            if(!s.date){ alert('날짜를 선택하세요.'); return; }
            var cb = s.onApply, dt = s.date;
            var result = cb ? cb(dt) : undefined;
            if(result !== false) hide();
        });

        $('#gSdpClear').on('click', function(){
            var cb = s.onApply;
            var result = cb ? cb(null) : undefined;
            if(result !== false) hide();
        });

        $('#gSdpCancel, #gSdpClose').on('click', function(){ hide(); if(s.onCancel) s.onCancel(); });

        $(document).on('click.globalSDP', function(e){
            if(s.justOpened) return;
            if(!$('#globalSDP').is(':visible')) return;
            if($(e.target).closest('#globalSDP').length) return;
            var excluded = false;
            $.each(s.excludeSelectors, function(_, sel){
                if($(e.target).closest(sel).length){ excluded = true; return false; }
            });
            if(!excluded) hide();
        });

        $(document).on('keydown.globalSDP', function(e){
            if(!$('#globalSDP').is(':visible')) return;
            if(e.keyCode === 27 || e.key === 'Escape'){
                hide();
                if(s.onCancel) s.onCancel();
            }
        });
    }

    function hide(){
        $('#globalSDP').hide();
    }

    function open(opts){
        opts = opts || {};
        ensureDOM();
        init();

        s.date      = opts.date      || null;
        s.allowClear= opts.allowClear || false;
        s.onApply   = opts.onApply   || null;
        s.onCancel  = opts.onCancel  || null;
        s.excludeSelectors = opts.excludeSelectors || [];

        if(s.date){ $('#gSdpCal').datepicker('setDate', s.date); }
        else { $('#gSdpCal').datepicker('clearDates'); }
        $('#gSdpVal').text(s.date||'');
        $('#gSdpClear').toggle(!!s.allowClear);

        var $p = $('#globalSDP');
        if($p.parent()[0] !== document.body){ $('body').append($p); }
        $p.show();

        var px = (opts.px !== undefined) ? opts.px : _mx;
        var py = (opts.py !== undefined) ? opts.py : _my;
        var pw = $p.outerWidth()||280, ph = $p.outerHeight()||320;
        var ww = $(window).width(), wh = $(window).height();
        $p.css({ left: Math.min(px, ww-pw-10), top: Math.min(py+8, wh-ph-10) });

        s.justOpened = true;
        setTimeout(function(){ s.justOpened = false; }, 200);
    }

    return { open:open, hide:hide };
})();
// ===== Global Single Date Picker End =====

// ===== Trip Schedule Calendar Modal =====
window.TripScheduleCalendarModal = (function(){
    var s = {
        userNm: null, newStDt: null, newEdDt: null, schedules: [],
        onForceSave: null, onCancel: null, inited: false
    };

    var SCHEDULE_COLORS = [
        '#FFE5E5', '#E5F3FF', '#E5FFE5', '#FFF9E5', '#F0E5FF',
        '#FFE5F0', '#E5FFFF', '#FFF0E5', '#FFFFE5', '#E5E5FF'
    ];

    function getDayOfWeek(d) {
        return d.format('d');
    }

    function getMonthCalendarGrid(year, month) {
        var firstDay = moment([year, month - 1, 1]);
        var lastDay = moment([year, month - 1, 1]).endOf('month');
        var startDow = firstDay.format('d');

        var grid = [];
        var row = new Array(parseInt(startDow)).fill(null);
        for (var d = 1; d <= lastDay.date(); d++) {
            row.push(d);
            if (row.length === 7) {
                grid.push(row);
                row = [];
            }
        }
        if (row.length > 0) {
            while (row.length < 7) row.push(null);
            grid.push(row);
        }
        return grid;
    }

    function getSchedulesForDate(dtStr) {
        return (s.schedules || []).filter(function(sch) {
            var stDt = sch.tripStDtm ? sch.tripStDtm.substring(0, 8) : null;
            var edDt = sch.tripEdDtm ? sch.tripEdDtm.substring(0, 8) : null;
            return stDt && edDt && stDt <= dtStr && dtStr <= edDt;
        });
    }

    function isInNewRange(dtStr) {
        return s.newStDt && s.newEdDt && s.newStDt <= dtStr && dtStr <= s.newEdDt;
    }

    function buildCalendarHTML() {
        var stMoment = moment(s.newStDt, 'YYYY-MM-DD');
        var edMoment = moment(s.newEdDt, 'YYYY-MM-DD');

        var months = [];
        var current = stMoment.clone().startOf('month');
        var end = edMoment.clone().endOf('month');

        while (current.isSameOrBefore(end)) {
            months.push({ year: current.year(), month: current.month() + 1 });
            current.add(1, 'month');
        }

        var html = '<div class="tsc-legend">' +
            '<span class="tsc-legend-item"><span class="tsc-legend-new">신청하려는 일정</span></span>' +
            '<span class="tsc-legend-item"><span class="tsc-legend-existing">기존 출장 일정</span></span>' +
            '</div>' +
            '<div class="tsc-calendars">';

        months.forEach(function(m) {
            var grid = getMonthCalendarGrid(m.year, m.month);
            var monthStr = m.year + '년 ' + (m.month < 10 ? '0' : '') + m.month + '월';
            html += '<div class="tsc-month"><div class="tsc-month-title">' + monthStr + '</div>' +
                '<table class="tsc-calendar"><thead><tr>';

            var dayNames = ['일', '월', '화', '수', '목', '금', '토'];
            dayNames.forEach(function(d) {
                html += '<th class="tsc-dow">' + d + '</th>';
            });
            html += '</tr></thead><tbody>';

            grid.forEach(function(row) {
                html += '<tr>';
                row.forEach(function(day) {
                    var dtStr = '';
                    var cellSchedules = [];
                    if (day) {
                        dtStr = m.year + (m.month < 10 ? '0' : '') + m.month + (day < 10 ? '0' : '') + day;
                        cellSchedules = getSchedulesForDate(dtStr);
                    }
                    var isNew = day && isInNewRange(dtStr);
                    var classes = 'tsc-cell' + (isNew ? ' tsc-cell-new' : '') + (!day ? ' tsc-cell-empty' : '');
                    html += '<td class="' + classes + '">';
                    if (day) {
                        html += '<div class="tsc-day-num">' + day + '</div>';
                        if (cellSchedules.length > 0) {
                            html += '<div class="tsc-schedules">';
                            cellSchedules.forEach(function(sch, idx) {
                                var color = SCHEDULE_COLORS[idx % SCHEDULE_COLORS.length];
                                html += '<div class="tsc-schedule-item" style="background-color:' + color + ';">' +
                                    sch.docType + ' ' + (sch.docNo || '') + '</div>';
                            });
                            html += '</div>';
                        }
                    }
                    html += '</td>';
                });
                html += '</tr>';
            });
            html += '</tbody></table></div>';
        });

        html += '</div>';
        return html;
    }

    function buildModalHTML() {
        var calendarHTML = buildCalendarHTML();
        return '<div id="tscModal" class="tsc-modal">' +
            '<div class="tsc-modal-content">' +
            '<div class="tsc-modal-header">' +
            '<span class="tsc-modal-title">' + (s.userNm || '') + '님의 출장 일정</span>' +
            '<button class="tsc-modal-close" id="tscClose">&#x2715;</button>' +
            '</div>' +
            '<div class="tsc-modal-body">' + calendarHTML + '</div>' +
            '<div class="tsc-modal-footer">' +
            '<button class="tsc-btn tsc-btn-force" id="tscForceSave">그래도 저장</button>' +
            '<button class="tsc-btn tsc-btn-cancel" id="tscCancel">취소</button>' +
            '</div>' +
            '</div>' +
            '<div class="tsc-modal-backdrop"></div>' +
            '</div>';
    }

    function ensureDOM() {
        if (!$('#tscModal').length) {
            var html = buildModalHTML();
            $('body').append(html);
            attachEventHandlers();
        } else {
            $('#tscModal').replaceWith(buildModalHTML());
            attachEventHandlers();
        }
    }

    function attachEventHandlers() {
        $('#tscClose, #tscCancel').on('click', function() { hide(); if (s.onCancel) s.onCancel(); });
        $('#tscForceSave').on('click', function() {
            if (s.onForceSave) s.onForceSave();
            hide();
        });
        $('.tsc-modal-backdrop').on('click', function() { hide(); if (s.onCancel) s.onCancel(); });
    }

    function hide() {
        $('#tscModal').remove();
    }

    function open(opts) {
        opts = opts || {};
        s.userNm = opts.userNm || '';
        s.newStDt = opts.newStDt || null;
        s.newEdDt = opts.newEdDt || null;
        s.schedules = opts.schedules || [];
        s.onForceSave = opts.onForceSave || null;
        s.onCancel = opts.onCancel || null;

        ensureDOM();
        $('#tscModal').fadeIn(200);
    }

    return { open: open, hide: hide };
})();
// ===== Trip Schedule Calendar Modal End =====

// 입력 그리드 순번(No.) 재정립 전역 공통 함수 (Uncaught TypeError: $.gridNoSet is not a function 예방)
if (typeof $ !== 'undefined' && !$.gridNoSet) {
	$.gridNoSet = function(gridObj, key) {
		if (!gridObj) return;
		var gridTarget = gridObj.target ? gridObj.target : (gridObj.list ? gridObj : null);
		if (!gridTarget) return;

		var gridList = (typeof gridTarget.getList === 'function') ? gridTarget.getList() : gridTarget.list;
		if (gridList && gridList.length > 0) {
			var keyName = key || "sanctnSn";
			$.each(gridList, function (idx, elem) {
				if (typeof gridTarget.setValue === 'function') {
					gridTarget.setValue(idx, keyName, idx + 1);
				} else {
					elem[keyName] = idx + 1;
				}
			});
			if (typeof gridTarget.repaint === 'function') {
				gridTarget.repaint();
			}
		}
	};
}

/**
 * 결재선 단일 행이 반려 상태인지 판정하는 공통 헬퍼 (PC/모바일 공용 정본)
 * @param {Object} r - 결재선 행
 * @return {boolean}
 */
function gbsIsApprovalRowRejected(r) {
	if (!r) return false;
	return r.apprRejectYn === 'Y' || r.APPR_REJECT_YN === 'Y' || r.sanctnSttusNm === '반려' || r.sanctnStsNm === '반려' || r.sanctnSttus === 'R';
}

/**
 * 결재상태 셀 HTML 공통 렌더러 (반려/승인/미승인)
 * - 반려(apprRejectYn='Y' 또는 상태명 '반려') -> 빨간색 굵은 글씨
 * - 승인 -> 파란색 굵은 글씨, 미승인 -> 빨간색 굵은 글씨, 그 외 -> 원문 그대로
 * @param {string} val - 결재상태명 (sanctnSttusNm)
 * @param {Object} [row] - 결재선 행 (apprRejectYn 판정용)
 * @return {string}
 */
function gbsApprovalStatusHtml(val, row) {
	if (gbsIsApprovalRowRejected(row) || val === '반려') {
		return '<span style="color: #d9534f; font-weight: bold;">반려</span>';
	}
	if (val === '승인') {
		return '<span style="color: #2e6da4; font-weight: bold;">승인</span>';
	}
	if (val === '미승인') {
		return '<span style="color: #d9534f; font-weight: bold;">미승인</span>';
	}
	return val;
}

/* =========================================================================
 * [2단계] ETO 글로벌 프로세스 플로우 네비게이터 & 세션 컨텍스트 연동 (Minimal Diff)
 * ========================================================================= */
var ETO_FLOW_PAGES = [
	'CR0201M01', 'WB2101M03', 'WB2201M02', 'BM1402M01', 'SM0301M01', 'PM0301M01',
	'BM0101M02', 'BM0201M01', 'BM0501M01', 'BM1101M01', 'BM1401M01', 'BM1601M01', 'BM1901M01',
	'CR0101M01', 'CR0301M01', 'CR0501M01', 'CR0701M01', 'CR0801M01', 'CR0901M01', 'CR1001M01',
	'CR1101M01', 'CR1301M01', 'CR1801M01', 'CR5001M01', 'DW0201M01', 'DW0302M01', 'PM0101M01',
	'QM0101M01', 'SM0101M01', 'SM0201M01', 'SM0701M01', 'SM1001M01', 'SM5001M02', 'SM6001M01',
	'SM6101M01', 'TR0101M01', 'WB0601M01', 'WB0701M01', 'WB2101M02',
	'CM1001M01', 'CM1002M01', 'CM1003M01', 'CM1004M01', 'CM1005M01', 'CM1006M01', 'WB2001M01', 'WB2401M01'
];

function getFlowStorageKey() {
	var userId = (typeof jwt !== 'undefined' && jwt && jwt.userId) ? jwt.userId : 'USER';
	return 'GBS_FLOW_CONTEXT_' + userId;
}

function getCurrentFlowPgmId() {
	var pathMatch = (window.location && window.location.pathname) ? window.location.pathname.match(/([A-Za-z0-9]+)\.html$/i) : null;
	if (pathMatch && pathMatch[1]) {
		return pathMatch[1].toUpperCase();
	}
	return $('#pgmId').val() || '';
}

function getFlowContext() {
	try {
		var raw = sessionStorage.getItem('GBS_FLOW_CONTEXT');
		if (!raw) {
			raw = localStorage.getItem(getFlowStorageKey());
			if (raw) {
				sessionStorage.setItem('GBS_FLOW_CONTEXT', raw);
			}
		}
		return raw ? JSON.parse(raw) : null;
	} catch (e) {
		return null;
	}
}

function getFlowUrlParams() {
	if (typeof gfn_getParam === 'function') {
		return gfn_getParam() || {};
	}
	var params = {};
	try {
		var search = (window.location && window.location.search) ? window.location.search : '';
		if (!search) return params;
		if (typeof URLSearchParams === 'function') {
			var sp = new URLSearchParams(search);
			sp.forEach(function(value, key) {
				params[key] = value;
			});
			return params;
		}
		var query = search.charAt(0) === '?' ? search.substring(1) : search;
		if (!query) return params;
		var pairs = query.split('&');
		for (var i = 0; i < pairs.length; i++) {
			if (!pairs[i]) continue;
			var idx = pairs[i].indexOf('=');
			var key = idx >= 0 ? pairs[i].substring(0, idx) : pairs[i];
			var val = idx >= 0 ? pairs[i].substring(idx + 1) : '';
			try {
				key = decodeURIComponent(key.replace(/\+/g, ' '));
				val = decodeURIComponent(val.replace(/\+/g, ' '));
			} catch (e) {}
			if (key) params[key] = val;
		}
	} catch (e) {}
	return params;
}

function setFlowContext(ordrsNo, histNo, clntNm, coCd) {
	if (!ordrsNo) return;
	var prev = getFlowContext();
	var sameOrdrs = !!(prev && prev.ordrsNo && String(prev.ordrsNo) === String(ordrsNo));
	var ctx = {
		ordrsNo: String(ordrsNo),
		histNo: (histNo !== undefined && histNo !== null && histNo !== '') ? String(histNo) : (sameOrdrs && prev.histNo ? String(prev.histNo) : '0'),
		clntNm: clntNm || (sameOrdrs && prev.clntNm ? prev.clntNm : ''),
		coCd: coCd || (sameOrdrs && prev.coCd ? prev.coCd : '')
	};
	var json = JSON.stringify(ctx);
	try {
		sessionStorage.setItem('GBS_FLOW_CONTEXT', json);
	} catch (e) {}
	try {
		localStorage.setItem(getFlowStorageKey(), json);
	} catch (e) {}
	updateTopFlowBarUI(ctx);
}

function clearFlowContext() {
	try {
		sessionStorage.removeItem('GBS_FLOW_CONTEXT');
	} catch (e) {}
	try {
		localStorage.removeItem(getFlowStorageKey());
	} catch (e) {}
	updateTopFlowBarUI(null);
}

function updateTopFlowBarUI(ctx) {
	ctx = (ctx === undefined) ? getFlowContext() : ctx;
	var $bar = $('#topProcessFlowBar');
	if (!$bar.length) return;
	$bar.css('display', 'inline-flex');
	if (ctx && ctx.ordrsNo) {
		var shortText = ctx.ordrsNo + (ctx.histNo ? '-' + ctx.histNo : '');
		var fullText = shortText + (ctx.clntNm ? ' (' + ctx.clntNm + ')' : '');
		$('#topFlowPjtLabel').text(shortText);
		$('#topFlowPjtText').attr('title', fullText + ' [클릭 시 전체 ETO 맵 열기]');
		$('#topFlowPjtClearBtn').css('display', 'inline-flex');
	} else {
		$('#topFlowPjtLabel').text('선택');
		$('#topFlowPjtText').attr('title', '프로젝트 선택 [클릭 시 전체 ETO 맵 열기]');
		$('#topFlowPjtClearBtn').css('display', 'none');
	}
	var curPgm = getCurrentFlowPgmId();
	if (curPgm) {
		$('.top_flow_btn').removeClass('active');
		$('#flowBtn_' + curPgm).addClass('active');
	}
}

function jumpFlowStep(url, pgmId) {
	var ctx = getFlowContext();
	var targetUrl = url;
	if (ctx && ctx.ordrsNo) {
		var sep = targetUrl.indexOf('?') >= 0 ? '&' : '?';
		targetUrl += sep + 'ordrsNo=' + encodeURIComponent(ctx.ordrsNo) + '&histNo=' + encodeURIComponent(ctx.histNo || '0');
		if (ctx.coCd) {
			targetUrl += '&coCd=' + encodeURIComponent(ctx.coCd);
		}
		targetUrl += '&flow=Y';
	}
	location.href = targetUrl;
}

function initTopFlowBar() {
	var urlParam = getFlowUrlParams();
	if (urlParam.ordrsNo) {
		setFlowContext(urlParam.ordrsNo, urlParam.histNo, urlParam.clntNm, urlParam.coCd);
	}
	var ctx = getFlowContext();
	$('#topProcessFlowBar').css('display', 'inline-flex');
	updateTopFlowBarUI(ctx);
	initGlobalTooltipToggle();

	$(window).off('storage.topFlowBar').on('storage.topFlowBar', function(e) {
		var evt = e.originalEvent || e;
		if (!evt || evt.key !== getFlowStorageKey()) return;
		var nextCtx = null;
		try {
			if (evt.newValue) {
				sessionStorage.setItem('GBS_FLOW_CONTEXT', evt.newValue);
				nextCtx = JSON.parse(evt.newValue);
			} else {
				sessionStorage.removeItem('GBS_FLOW_CONTEXT');
				nextCtx = null;
			}
		} catch (err) {}
		updateTopFlowBarUI(nextCtx);
	});
}

var GBS_TOOLTIP_SELECTORS = [
	'.issue-row-popover',
	'.pm07-common-popover', '#pm07CommonVacationPopover',
	'.bm19-info-popover', '#bm19InfoPopover',
	'.wb-issue-popover', '#wbIssuePopover', '#cm11IssuePopover',
	'.wb22-issue-popover', '#wb22IssuePopover',
	'.wb-schedule-popover', '#wbSchedulePopover',
	'.bar-tooltip', '#barTooltip',
	'.gantt-tooltip', '#ganttTooltip',
	'#tip.tooltip',
	'.memo-history-popover', '#memoHistoryPopover',
	'.remark-history-popover', '#remarkHistoryPopover',
	'.cr0202p01-info-popover', '#cr0202p01InfoPopover',
	'.cr0202p02-info-popover', '#cr0202p02InfoPopover',
	'#cr02BadgePopover',
	'.vacation-info-popover', '#vacationInfoPopover', '#dayInfoPopover',
	'.cal-tooltip', '#calTooltip',
	'#salesCdHoverTip', '#node-tooltip',
	'.ui-tooltip', '.popover[role="tooltip"]', '.tooltip.in', '.tooltip.show',
	'.gbs-tooltip-el', '[data-gbs-tooltip="Y"]'
].join(', ');

function getGlobalTooltipStorageKey() {
	var userId = (typeof jwt !== 'undefined' && jwt && jwt.userId) ? jwt.userId : 'USER';
	return 'GBS_TOOLTIP_ENABLED_' + userId;
}

function isGlobalTooltipEnabled() {
	try {
		var saved = localStorage.getItem(getGlobalTooltipStorageKey());
		return saved === 'Y';
	} catch (e) {
		return false;
	}
}

function ensureGlobalTooltipToggleStyle() {
	if (typeof document === 'undefined' || !document.head) return;
	if (document.getElementById('gbsGlobalTooltipToggleStyle')) return;
	var scopedSelectors = GBS_TOOLTIP_SELECTORS.split(',').map(function(s) {
		var trimmed = s.trim();
		return 'html.gbs-tooltip-disabled ' + trimmed + ', body.gbs-tooltip-disabled ' + trimmed;
	}).join(', ');
	var style = document.createElement('style');
	style.id = 'gbsGlobalTooltipToggleStyle';
	style.type = 'text/css';
	style.textContent = scopedSelectors + ' { display: none !important; visibility: hidden !important; opacity: 0 !important; pointer-events: none !important; }';
	document.head.appendChild(style);
}

function applyGlobalTooltipState(enabled) {
	var isOn = (enabled !== undefined) ? !!enabled : isGlobalTooltipEnabled();
	ensureGlobalTooltipToggleStyle();
	try {
		if (document.documentElement) {
			document.documentElement.classList.toggle('gbs-tooltip-disabled', !isOn);
		}
		if (document.body) {
			document.body.classList.toggle('gbs-tooltip-disabled', !isOn);
		}
	} catch (e) {}
	var $chk = $('#topTooltipToggleChk');
	if ($chk.length && $chk.prop('checked') !== isOn) {
		$chk.prop('checked', isOn);
	}
	if (!isOn) {
		try {
			$(GBS_TOOLTIP_SELECTORS).hide();
		} catch (e) {}
	}
}

function setGlobalTooltipEnabled(enabled) {
	var isOn = !!enabled;
	try {
		localStorage.setItem(getGlobalTooltipStorageKey(), isOn ? 'Y' : 'N');
	} catch (e) {}
	applyGlobalTooltipState(isOn);
}

function initGlobalTooltipToggle() {
	applyGlobalTooltipState(isGlobalTooltipEnabled());
	$(window).off('storage.gbsTooltipToggle').on('storage.gbsTooltipToggle', function(e) {
		var evt = e.originalEvent || e;
		if (!evt || evt.key !== getGlobalTooltipStorageKey()) return;
		applyGlobalTooltipState(evt.newValue === 'Y');
	});
}

$(function() {
	initGlobalTooltipToggle();
});

function applyFlowContext(callback, options) {
	var opts = options || {};
	var urlParam = getFlowUrlParams();
	var isUrlFlow = (urlParam.flow === 'Y' || !!urlParam.ordrsNo || !!urlParam.salesCd || !!urlParam.clntNm || !!urlParam.clntPjt || !!urlParam.pchsClntNm || !!urlParam.prdtCd || !!urlParam.prdtNm || !!urlParam.matrCd || !!urlParam.matrNm);
	var ctx = getFlowContext();

	if (opts.onlyOnUrlFlow && !isUrlFlow) {
		return null;
	}

	var ordrsNo = urlParam.ordrsNo || (ctx ? ctx.ordrsNo : '');
	var histNo = urlParam.histNo || (ctx ? ctx.histNo : '');
	var coCd = urlParam.coCd || (isUrlFlow && ctx ? (ctx.coCd || '') : '');
	var salesCd = urlParam.salesCd || '';
	var clntNm = urlParam.clntNm || (isUrlFlow && ctx ? (ctx.clntNm || '') : '');
	var clntPjt = urlParam.clntPjt || '';
	var clntPjtNm = urlParam.clntPjtNm || '';
	var pchsClntNm = urlParam.pchsClntNm || '';
	var prdtCd = urlParam.prdtCd || '';
	var prdtNm = urlParam.prdtNm || '';
	var matrCd = urlParam.matrCd || '';
	var matrNm = urlParam.matrNm || '';
	var searchValue = urlParam.searchValue || '';

	if (!ordrsNo && !salesCd && !clntNm && !clntPjt && !coCd && !pchsClntNm && !prdtCd && !prdtNm && !matrCd && !matrNm && !searchValue) {
		return null;
	}

	if (coCd && opts.bindCoCd !== false) {
		var $coSel = $(opts.coCdSelector || '#coCd_S');
		if ($coSel.length && $coSel.find('option[value="' + coCd + '"]').length > 0) {
			$coSel.val(coCd);
		}
	}

	var boundOrdrs = false;
	if (ordrsNo && opts.bindOrdrsNo !== false) {
		var $ordrsInput = $(opts.ordrsNoSelector || '#ordrsNo_S');
		if ($ordrsInput.length) {
			$ordrsInput.val(ordrsNo);
			boundOrdrs = true;
		}
	}

	if (opts.bindSalesCd !== false) {
		var $salesInput = $(opts.salesCdSelector || '#salesCd_S');
		if ($salesInput.length) {
			var targetSales = salesCd || ((!boundOrdrs && !opts.exactSalesCdOnly) ? ordrsNo : '');
			if (targetSales) {
				$salesInput.val(targetSales);
			}
		}
	}

	if (opts.bindClntNm && clntNm) {
		var $clntInput = $(opts.clntNmSelector || '#ordrsClntNm_S');
		if ($clntInput.length) {
			$clntInput.val(clntNm);
		}
	}

	if (opts.clearEndYn && isUrlFlow) {
		var $endSel = $(opts.endYnSelector || '#endYn_S');
		if ($endSel.length && $endSel.find('option[value=""]').length > 0) {
			$endSel.val('');
		}
	}

	if (opts.widenDateRange && isUrlFlow && typeof moment === 'function') {
		var fmt = opts.dateFormat || 'YYYY-MM-DD';
		var fromVal = moment().subtract(opts.widenYearsBack || 10, 'years').startOf('year').format(fmt);
		var toVal = moment().add(opts.widenYearsForward || 1, 'years').endOf('year').format(fmt);
		if (opts.dateFromSelector && $(opts.dateFromSelector).length) $(opts.dateFromSelector).val(fromVal);
		if (opts.dateToSelector && $(opts.dateToSelector).length) $(opts.dateToSelector).val(toVal);
	}

	var flowInfo = {
		ordrsNo: ordrsNo,
		histNo: histNo,
		coCd: coCd,
		salesCd: salesCd,
		clntNm: clntNm,
		clntPjt: clntPjt,
		clntPjtNm: clntPjtNm,
		pchsClntNm: pchsClntNm,
		prdtCd: prdtCd,
		prdtNm: prdtNm,
		matrCd: matrCd,
		matrNm: matrNm,
		searchValue: searchValue,
		flow: urlParam.flow || '',
		fromUrl: isUrlFlow
	};

	if (typeof callback === 'function') {
		callback(ordrsNo, histNo, flowInfo);
	}
	return flowInfo;
}

var _gbsTeamsEmailCache = {};
var _gbsTeamsEmailPending = {};
var _gbsUserContactCache = {};
var _gbsUserContactPending = {};

function ensureTeamsChatStyle() {
	if (typeof document === 'undefined' || !document.head) return;
	if (document.getElementById('gbsTeamsChatStyle')) return;
	var style = document.createElement('style');
	style.id = 'gbsTeamsChatStyle';
	style.type = 'text/css';
	style.textContent =
		'.ax5_grid button.gbs-teams-chat-btn, button.gbs-teams-chat-btn {' +
			'display: inline-flex; align-items: center; justify-content: center;' +
			'width: 17px !important; min-width: 17px !important; height: 17px !important;' +
			'margin: 0 0 0 4px !important; padding: 0 !important;' +
			'font-size: 10px; line-height: 1 !important; color: #7C83DB;' +
			'background-color: #F3F4FC; border: 1px solid #C5CAE9; border-radius: 4px;' +
			'cursor: pointer; vertical-align: middle; flex-shrink: 0;' +
			'transition: background-color 0.15s ease, border-color 0.15s ease, color 0.15s ease, transform 0.1s ease;' +
		'}' +
		'.ax5_grid button.gbs-teams-chat-btn:hover, button.gbs-teams-chat-btn:hover {' +
			'color: #5B63C8; background-color: #E4E7FA; border-color: #9FA8E8; transform: scale(1.08);' +
		'}' +
		'.ax5_grid button.gbs-phone-call-btn, button.gbs-phone-call-btn {' +
			'display: inline-flex; align-items: center; justify-content: center;' +
			'width: 17px !important; min-width: 17px !important; height: 17px !important;' +
			'margin: 0 0 0 3px !important; padding: 0 !important;' +
			'font-size: 10px; line-height: 1 !important; color: #499E76;' +
			'background-color: #EFF9F4; border: 1px solid #BEE3D0; border-radius: 4px;' +
			'cursor: pointer; vertical-align: middle; flex-shrink: 0;' +
			'transition: background-color 0.15s ease, border-color 0.15s ease, color 0.15s ease, transform 0.1s ease;' +
		'}' +
		'.ax5_grid button.gbs-phone-call-btn:hover, button.gbs-phone-call-btn:hover {' +
			'color: #2E7D5B; background-color: #DCF2E7; border-color: #8CCFB0; transform: scale(1.08);' +
		'}';
	document.head.appendChild(style);
}

function attachTeamsChatToApprovalColumns(columns) {
	var hasTodoCfOpn = false;
	var nameCols = [];
	var scan = function (cols) {
		if (!Array.isArray(cols)) return;
		for (var i = 0; i < cols.length; i++) {
			var col = cols[i];
			if (!col) continue;
			if (Array.isArray(col.columns)) {
				scan(col.columns);
				continue;
			}
			if (col.key === 'todoCfOpn') {
				hasTodoCfOpn = true;
			} else if (col.key === 'name' && col.label === '성명' && !col.formatter && !col.editor) {
				nameCols.push(col);
			}
		}
	};
	scan(columns);
	if (!hasTodoCfOpn || nameCols.length === 0) return;

	for (var j = 0; j < nameCols.length; j++) {
		var targetCol = nameCols[j];
		if (targetCol.width !== undefined && /^\d+$/.test(String(targetCol.width)) && Number(targetCol.width) < 115) {
			targetCol.width = 115;
		}
		targetCol.formatter = function () {
			var item = this.item || {};
			var uid = item.usrNm || item.todoId || item.wbsSharngUserId || item.id || '';
			if (typeof formatTeamsChatName === 'function') {
				return formatTeamsChatName(uid, this.value, item.email, item.telNo);
			}
			return this.value || '';
		};
	}
}

function escapeTeamsHtml(str) {
	if (str === undefined || str === null) return '';
	return String(str)
		.replace(/&/g, '&amp;')
		.replace(/</g, '&lt;')
		.replace(/>/g, '&gt;')
		.replace(/"/g, '&quot;')
		.replace(/'/g, '&#39;');
}

function normalizeValidTeamsEmail(rawEmail) {
	if (rawEmail === undefined || rawEmail === null) return '';
	var s = String(rawEmail).trim();
	if (!s) return '';
	var lower = s.toLowerCase();
	if (lower === 'null' || lower === 'undefined' || lower === 'n/a' || lower === 'none') return '';
	if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(s)) return '';
	return s;
}

function normalizeValidPhoneNo(rawPhone) {
	if (rawPhone === undefined || rawPhone === null) return '';
	var s = String(rawPhone).trim();
	if (!s) return '';
	var lower = s.toLowerCase();
	if (lower === 'null' || lower === 'undefined' || lower === 'n/a' || lower === 'none') return '';
	var digits = s.replace(/[^0-9]/g, '');
	if (digits.length < 7 || /^0+$/.test(digits)) return '';
	return s;
}

function resolveUserContact(userId, callback) {
	var uid = userId ? String(userId).trim() : '';
	if (!uid || uid === 'SYSTEM') {
		if (typeof callback === 'function') callback({ email: '', telNo: '' });
		return;
	}
	if (Object.prototype.hasOwnProperty.call(_gbsUserContactCache, uid)) {
		if (typeof callback === 'function') callback(_gbsUserContactCache[uid]);
		return;
	}
	if (_gbsUserContactPending[uid]) {
		if (typeof callback === 'function') _gbsUserContactPending[uid].push(callback);
		return;
	}
	_gbsUserContactPending[uid] = typeof callback === 'function' ? [callback] : [];
	postAjax("/admin/cm/cm06/selectUserInfo", { userId: uid }, null, function(data) {
		var info = (data && data.userInfo) ? data.userInfo : null;
		var resolvedEmail = info ? normalizeValidTeamsEmail(info.email) : '';
		var resolvedTelNo = info ? normalizeValidPhoneNo(info.telNo) : '';
		var contact = { email: resolvedEmail, telNo: resolvedTelNo };
		_gbsUserContactCache[uid] = contact;
		_gbsTeamsEmailCache[uid] = resolvedEmail;
		var callbacks = _gbsUserContactPending[uid] || [];
		delete _gbsUserContactPending[uid];
		for (var i = 0; i < callbacks.length; i++) {
			try { callbacks[i](contact); } catch (e) {}
		}
	}, false);
}

function resolveTeamsChatEmail(userId, callback) {
	var uid = userId ? String(userId).trim() : '';
	if (uid && Object.prototype.hasOwnProperty.call(_gbsTeamsEmailCache, uid)) {
		if (typeof callback === 'function') callback(_gbsTeamsEmailCache[uid]);
		return;
	}
	resolveUserContact(uid, function(contact) {
		if (typeof callback === 'function') callback(contact ? contact.email : '');
	});
}

function renderTeamsChatButtonTag(userId, userName, targetEmail) {
	var uid = userId ? String(userId).trim() : '';
	var unm = userName ? String(userName).trim() : '';
	var emailStr = normalizeValidTeamsEmail(targetEmail);
	if (!emailStr) return '';
	var title = (unm ? unm + '님과 ' : '') + 'Teams 채팅 열기 (' + emailStr + ')';
	return '<button type="button" class="gbs-teams-chat-btn"'
		+ ' data-user-id="' + escapeTeamsHtml(uid) + '"'
		+ ' data-user-nm="' + escapeTeamsHtml(unm) + '"'
		+ ' data-email="' + escapeTeamsHtml(emailStr) + '"'
		+ ' title="' + escapeTeamsHtml(title) + '"'
		+ ' onmousedown="if(event&&event.stopPropagation)event.stopPropagation();"'
		+ ' onclick="openTeamsChatFromBtn(this, event);"'
		+ ' ondblclick="if(event&&event.stopPropagation)event.stopPropagation();">'
		+ '<i class="fa fa-comments"></i></button>';
}

function fillTeamsChatSlots(uid, resolvedEmail) {
	if (typeof document === 'undefined') return;
	var slots = document.querySelectorAll('.gbs-teams-chat-slot');
	for (var i = slots.length - 1; i >= 0; i--) {
		var slot = slots[i];
		if ((slot.getAttribute('data-user-id') || '') !== uid) continue;
		if (!resolvedEmail) {
			if (slot.parentNode) slot.parentNode.removeChild(slot);
			continue;
		}
		var unm = slot.getAttribute('data-user-nm') || '';
		slot.outerHTML = renderTeamsChatButtonTag(uid, unm, resolvedEmail);
	}
}

function openTeamsChat(userId, userName, email) {
	var uid = userId ? String(userId).trim() : '';
	var unm = userName ? String(userName).trim() : '';
	var launch = function(targetEmail) {
		var validEmail = normalizeValidTeamsEmail(targetEmail);
		if (!validEmail) {
			alert((unm ? unm + "님의 " : "") + "유효한 이메일 정보가 없습니다.");
			return;
		}
		window.location.href = "msteams:/l/chat/0/0?users=" + encodeURIComponent(validEmail);
	};

	var directEmail = normalizeValidTeamsEmail(email);
	if (directEmail) {
		launch(directEmail);
		return;
	}
	if (!uid) {
		launch('');
		return;
	}
	resolveTeamsChatEmail(uid, launch);
}

function openTeamsChatFromBtn(btn, evt) {
	if (evt && typeof evt.stopPropagation === 'function') {
		evt.stopPropagation();
	}
	if (evt && typeof evt.preventDefault === 'function') {
		evt.preventDefault();
	}
	if (!btn) return;
	openTeamsChat(
		btn.getAttribute('data-user-id') || '',
		btn.getAttribute('data-user-nm') || '',
		btn.getAttribute('data-email') || ''
	);
}

function fillPhoneCallSlots(uid, resolvedTelNo) {
	if (typeof document === 'undefined') return;
	var slots = document.querySelectorAll('.gbs-phone-call-slot');
	for (var i = slots.length - 1; i >= 0; i--) {
		var slot = slots[i];
		if ((slot.getAttribute('data-user-id') || '') !== uid) continue;
		if (!resolvedTelNo) {
			if (slot.parentNode) slot.parentNode.removeChild(slot);
			continue;
		}
		var unm = slot.getAttribute('data-user-nm') || '';
		slot.outerHTML = renderPhoneCallButtonTag(uid, unm, resolvedTelNo);
	}
}

function buildSingleTeamsChatHtml(uid, unm, email) {
	var directEmail = normalizeValidTeamsEmail(email);
	if (directEmail) {
		_gbsTeamsEmailCache[uid] = directEmail;
		return renderTeamsChatButtonTag(uid, unm, directEmail);
	}
	if (email !== undefined) {
		_gbsTeamsEmailCache[uid] = '';
		return '';
	}
	if (!uid || uid === 'SYSTEM') {
		return '';
	}
	if (Object.prototype.hasOwnProperty.call(_gbsTeamsEmailCache, uid)) {
		var cachedEmail = _gbsTeamsEmailCache[uid];
		return cachedEmail ? renderTeamsChatButtonTag(uid, unm, cachedEmail) : '';
	}
	return null;
}

function buildSinglePhoneCallHtml(uid, unm, telNo) {
	var directTel = normalizeValidPhoneNo(telNo);
	if (directTel) {
		if (uid && Object.prototype.hasOwnProperty.call(_gbsUserContactCache, uid)) {
			_gbsUserContactCache[uid].telNo = directTel;
		}
		return renderPhoneCallButtonTag(uid, unm, directTel);
	}
	if (telNo !== undefined || !uid || uid === 'SYSTEM') {
		return '';
	}
	if (Object.prototype.hasOwnProperty.call(_gbsUserContactCache, uid)) {
		var cachedTel = _gbsUserContactCache[uid] ? _gbsUserContactCache[uid].telNo : '';
		return cachedTel ? renderPhoneCallButtonTag(uid, unm, cachedTel) : '';
	}
	return null;
}

function buildTeamsChatBtnHtml(userId, userName, email, telNo) {
	ensureTeamsChatStyle();
	var uid = userId ? String(userId).trim() : '';
	var unm = userName ? String(userName).trim() : '';
	var chatHtml = buildSingleTeamsChatHtml(uid, unm, email);
	var phoneHtml = buildSinglePhoneCallHtml(uid, unm, telNo);

	var needsResolve = (chatHtml === null || phoneHtml === null) && uid && uid !== 'SYSTEM';
	if (needsResolve) {
		resolveUserContact(uid, function(contact) {
			fillTeamsChatSlots(uid, contact ? contact.email : '');
			fillPhoneCallSlots(uid, contact ? contact.telNo : '');
		});
	}

	if (chatHtml === null) {
		chatHtml = '<span class="gbs-teams-chat-slot"'
			+ ' data-user-id="' + escapeTeamsHtml(uid) + '"'
			+ ' data-user-nm="' + escapeTeamsHtml(unm) + '"'
			+ ' style="display:none;"></span>';
	}
	if (phoneHtml === null) {
		phoneHtml = '<span class="gbs-phone-call-slot"'
			+ ' data-user-id="' + escapeTeamsHtml(uid) + '"'
			+ ' data-user-nm="' + escapeTeamsHtml(unm) + '"'
			+ ' style="display:none;"></span>';
	}
	return chatHtml + phoneHtml;
}

function formatTeamsChatName(userId, userName, email, telNo) {
	var unm = (userName !== undefined && userName !== null) ? String(userName).trim() : '';
	if (!unm) return '';
	return escapeTeamsHtml(unm) + buildTeamsChatBtnHtml(userId, unm, email, telNo);
}

function renderPhoneCallButtonTag(userId, userName, rawPhone) {
	var phoneStr = normalizeValidPhoneNo(rawPhone);
	if (!phoneStr) return '';
	var uid = userId ? String(userId).trim() : '';
	var unm = userName ? String(userName).trim() : '';
	var title = (unm ? unm + '님에게 ' : '') + '전화 걸기 (' + phoneStr + ')';
	return '<button type="button" class="gbs-phone-call-btn"'
		+ ' data-user-id="' + escapeTeamsHtml(uid) + '"'
		+ ' data-user-nm="' + escapeTeamsHtml(unm) + '"'
		+ ' data-phone="' + escapeTeamsHtml(phoneStr) + '"'
		+ ' title="' + escapeTeamsHtml(title) + '"'
		+ ' onmousedown="if(event&&event.stopPropagation)event.stopPropagation();"'
		+ ' onclick="openPhoneCallFromBtn(this, event);"'
		+ ' ondblclick="if(event&&event.stopPropagation)event.stopPropagation();">'
		+ '<i class="fa fa-phone"></i></button>';
}

function openPhoneCall(rawPhone, userName) {
	var validPhone = normalizeValidPhoneNo(rawPhone);
	if (!validPhone) {
		alert((userName ? userName + "님의 " : "") + "유효한 전화번호가 없습니다.");
		return;
	}
	var dialNo = validPhone.replace(/(?!^\+)[^0-9]/g, '');
	window.location.href = "tel:" + dialNo;
}

function openPhoneCallFromBtn(btn, evt) {
	if (evt && typeof evt.stopPropagation === 'function') {
		evt.stopPropagation();
	}
	if (evt && typeof evt.preventDefault === 'function') {
		evt.preventDefault();
	}
	if (!btn) return;
	openPhoneCall(
		btn.getAttribute('data-phone') || '',
		btn.getAttribute('data-user-nm') || ''
	);
}

/**
 * QM01 / WB24 자동 결재선 순서 및 병렬합의(AGREE) 정규화 공용 헬퍼
 * - APPR/결재/미지정 결재선은 병렬 합의(AGREE)로 통일 (COOP/POST/REF는 보존)
 * - opts.firstUserId(예: WB24 조치담당자)는 비임원인 경우 결재선 맨 앞으로 배치
 * - EMJ8105·kimjhv → ceo는 기존 등록·팀장 중복 여부와 무관하게 결재선 맨 뒤로 배치
 */
function normalizeTeamManagerApprovalLines(appArray, opts) {
	if (!$.isArray(appArray)) return [];
	var options = opts || {};
	var convertApprToAgree = (options.convertApprToAgree !== false);
	var firstKey = options.firstUserId ? String(options.firstUserId).trim().toLowerCase() : "";
	var execMidKeys = { "emj8105": true, "kimjhv": true };
	var execTopKeys = { "ceo": true };

	function getUserIdKey(item) {
		return String((item && (item.usrNm || item.todoId || item.id)) || "").trim().toLowerCase();
	}

	var firstItems = [];
	var normalItems = [];
	var midExecItems = [];
	var topExecItems = [];
	var shareItems = [];

	for (var i = 0; i < appArray.length; i++) {
		var item = appArray[i];
		if (!item) continue;
		if (item.gb === "공유") {
			shareItems.push(item);
			continue;
		}
		if (convertApprToAgree) {
			var curType = $.trim(item.lineType || "").toUpperCase();
			if (!curType || curType === "APPR" || curType === "APPROVAL" || curType === "결재") {
				item.lineType = "AGREE";
				item.lineTypeNm = "합의";
			} else if (!item.lineTypeNm) {
				item.lineTypeNm = (curType === "AGREE" ? "합의" : curType === "COOP" ? "협조" : curType === "POST" ? "후결" : curType === "REF" ? "참조" : "합의");
			}
		}
		var uid = getUserIdKey(item);
		if (execTopKeys[uid]) {
			topExecItems.push(item);
		} else if (execMidKeys[uid]) {
			midExecItems.push(item);
		} else if (firstKey && uid === firstKey) {
			firstItems.push(item);
		} else {
			normalItems.push(item);
		}
	}

	var reordered = firstItems.concat(normalItems, midExecItems, topExecItems, shareItems);
	Array.prototype.splice.apply(appArray, [0, appArray.length].concat(reordered));
	return appArray;
}
