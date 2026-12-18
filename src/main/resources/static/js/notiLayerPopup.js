(function() {
	if (window.__gbsNotiLayerInitialized) return;
	window.__gbsNotiLayerInitialized = true;

	var STORAGE_KEY = 'gbs_pending_noti_keys';
	var topZIndex = 10050;
	var openLayers = {};

	function injectStyles() {
		if (document.getElementById('gbsNotiLayerStyle')) return;
		var style = document.createElement('style');
		style.id = 'gbsNotiLayerStyle';
		style.textContent = ''
			+ '.gbs-noti-layer {'
			+ '  position: fixed;'
			+ '  background: #ffffff;'
			+ '  border: 1px solid #1b365d;'
			+ '  border-radius: 4px;'
			+ '  box-shadow: 0 8px 28px rgba(0, 0, 0, 0.28);'
			+ '  display: flex;'
			+ '  flex-direction: column;'
			+ '  overflow: hidden;'
			+ '  resize: both;'
			+ '  min-width: 480px;'
			+ '  min-height: 360px;'
			+ '}'
			+ '.gbs-noti-layer-head {'
			+ '  height: 34px;'
			+ '  line-height: 34px;'
			+ '  background: #1b365d;'
			+ '  color: #ffffff;'
			+ '  padding: 0 10px 0 14px;'
			+ '  display: flex;'
			+ '  align-items: center;'
			+ '  justify-content: space-between;'
			+ '  cursor: move;'
			+ '  user-select: none;'
			+ '  flex-shrink: 0;'
			+ '}'
			+ '.gbs-noti-layer-title {'
			+ '  font-size: 13px;'
			+ '  font-weight: bold;'
			+ '  overflow: hidden;'
			+ '  text-overflow: ellipsis;'
			+ '  white-space: nowrap;'
			+ '  padding-right: 10px;'
			+ '}'
			+ '.gbs-noti-layer-close {'
			+ '  background: transparent;'
			+ '  border: 0;'
			+ '  color: #ffffff;'
			+ '  font-size: 16px;'
			+ '  line-height: 1;'
			+ '  cursor: pointer;'
			+ '  padding: 2px 6px;'
			+ '  border-radius: 2px;'
			+ '}'
			+ '.gbs-noti-layer-close:hover {'
			+ '  background: rgba(255, 255, 255, 0.18);'
			+ '}'
			+ '.gbs-noti-layer-body {'
			+ '  position: relative;'
			+ '  flex: 1;'
			+ '  min-height: 0;'
			+ '  overflow: hidden;'
			+ '  width: 100%;'
			+ '  background: #ffffff;'
			+ '}'
			+ '.gbs-noti-layer-iframe {'
			+ '  width: 100%;'
			+ '  height: 100%;'
			+ '  border: 0;'
			+ '  display: block;'
			+ '  background: #ffffff;'
			+ '}'
			+ '.gbs-noti-drag-shield {'
			+ '  position: fixed;'
			+ '  inset: 0;'
			+ '  z-index: 99999;'
			+ '  cursor: move;'
			+ '  background: transparent;'
			+ '}';
		document.head.appendChild(style);
	}

	function closeLayer(notiKey) {
		var key = String(notiKey || '');
		var el = openLayers[key];
		if (el && el.parentNode) {
			el.parentNode.removeChild(el);
		}
		delete openLayers[key];
	}

	function bringToFront(el) {
		if (!el) return;
		topZIndex += 1;
		el.style.zIndex = String(topZIndex);
	}

	function bindDrag(layerEl, headEl) {
		headEl.addEventListener('mousedown', function(e) {
			if (e.target && e.target.closest && e.target.closest('.gbs-noti-layer-close')) return;
			e.preventDefault();
			bringToFront(layerEl);
			var startX = e.clientX;
			var startY = e.clientY;
			var origLeft = layerEl.offsetLeft;
			var origTop = layerEl.offsetTop;

			var shield = document.createElement('div');
			shield.className = 'gbs-noti-drag-shield';
			document.body.appendChild(shield);

			function onMove(ev) {
				var vw = window.innerWidth || document.documentElement.clientWidth;
				var vh = window.innerHeight || document.documentElement.clientHeight;
				var nextLeft = Math.max(0, Math.min(vw - 120, origLeft + (ev.clientX - startX)));
				var nextTop = Math.max(0, Math.min(vh - 40, origTop + (ev.clientY - startY)));
				layerEl.style.left = nextLeft + 'px';
				layerEl.style.top = nextTop + 'px';
			}

			function onUp() {
				document.removeEventListener('mousemove', onMove);
				document.removeEventListener('mouseup', onUp);
				if (shield && shield.parentNode) shield.parentNode.removeChild(shield);
			}

			document.addEventListener('mousemove', onMove);
			document.addEventListener('mouseup', onUp);
		});
	}

	function openLayerForKey(notiKey, idx, total) {
		var key = String(notiKey || '').trim();
		if (!key || openLayers[key]) return;
		if (typeof getCookie === 'function' && getCookie(key) != null) return;

		var vw = window.innerWidth || document.documentElement.clientWidth || 1280;
		var vh = window.innerHeight || document.documentElement.clientHeight || 800;
		var width = Math.min(920, Math.max(520, vw - 140));
		var height = Math.min(680, Math.max(440, vh - 110));
		var step = 36;
		var spread = Math.min(Math.max(total - 1, 0), 5);
		var baseLeft = Math.max(30, Math.round((vw - width) / 2) - Math.round((spread * step) / 2));
		var baseTop = Math.max(24, Math.round((vh - height) / 2) - Math.round((spread * step) / 2));
		var left = Math.min(Math.max(16, vw - width - 16), baseLeft + idx * step);
		var top = Math.min(Math.max(16, vh - height - 16), baseTop + idx * step);

		var layer = document.createElement('div');
		layer.className = 'gbs-noti-layer';
		layer.setAttribute('data-noti-key', key);
		layer.style.width = width + 'px';
		layer.style.height = height + 'px';
		layer.style.left = left + 'px';
		layer.style.top = top + 'px';
		bringToFront(layer);

		var head = document.createElement('div');
		head.className = 'gbs-noti-layer-head';

		var titleSpan = document.createElement('span');
		titleSpan.className = 'gbs-noti-layer-title';
		titleSpan.textContent = total > 1 ? ('공지사항 (' + (idx + 1) + '/' + total + ')') : '공지사항';

		var closeBtn = document.createElement('button');
		closeBtn.type = 'button';
		closeBtn.className = 'gbs-noti-layer-close';
		closeBtn.setAttribute('title', '닫기');
		closeBtn.textContent = '✕';
		closeBtn.addEventListener('click', function() {
			closeLayer(key);
		});

		head.appendChild(titleSpan);
		head.appendChild(closeBtn);

		var body = document.createElement('div');
		body.className = 'gbs-noti-layer-body';

		var iframe = document.createElement('iframe');
		iframe.className = 'gbs-noti-layer-iframe';
		iframe.src = '/static/html/cmn/notiPop.html?notiKey=' + encodeURIComponent(key) + '&inLayer=Y';
		body.appendChild(iframe);

		layer.appendChild(head);
		layer.appendChild(body);
		layer.addEventListener('mousedown', function() {
			bringToFront(layer);
		});

		bindDrag(layer, head);
		document.body.appendChild(layer);
		openLayers[key] = layer;
	}

	window.addEventListener('message', function(event) {
		var data = event && event.data;
		if (!data || typeof data !== 'object') return;
		if (data.type === 'GBS_CLOSE_NOTI_LAYER' && data.notiKey) {
			closeLayer(data.notiKey);
		} else if (data.type === 'GBS_NOTI_TITLE' && data.notiKey && data.title) {
			var el = openLayers[String(data.notiKey)];
			if (el) {
				var tEl = el.querySelector('.gbs-noti-layer-title');
				if (tEl) tEl.textContent = data.title;
			}
		} else if (data.type === 'GBS_NOTI_RESIZE' && data.notiKey) {
			var rEl = openLayers[String(data.notiKey)];
			if (!rEl || rEl.dataset.userResized === 'Y') return;
			var vw = window.innerWidth || document.documentElement.clientWidth || 1280;
			var vh = window.innerHeight || document.documentElement.clientHeight || 800;
			var maxW = Math.max(560, Math.min(1260, vw - 48));
			var maxH = Math.max(400, Math.min(860, vh - 48));
			var reqW = Number(data.width) || 0;
			var reqH = Number(data.height) || 0;
			if (reqW > 0) {
				var nextW = Math.max(640, Math.min(maxW, Math.ceil(reqW)));
				rEl.style.width = nextW + 'px';
				var curLeft = parseInt(rEl.style.left, 10) || 24;
				if (curLeft + nextW > vw - 16) {
					rEl.style.left = Math.max(16, vw - nextW - 16) + 'px';
				}
			}
			if (reqH > 0) {
				// 헤더 바 높이(34px) + 여유(12px) 포함
				var nextH = Math.max(420, Math.min(maxH, Math.ceil(reqH) + 46));
				rEl.style.height = nextH + 'px';
				var curTop = parseInt(rEl.style.top, 10) || 20;
				if (curTop + nextH > vh - 16) {
					rEl.style.top = Math.max(16, vh - nextH - 16) + 'px';
				}
			}
		}
	});

	function showPendingNoticeLayers() {
		var raw = null;
		try {
			raw = sessionStorage.getItem(STORAGE_KEY);
			if (!raw) return;
			sessionStorage.removeItem(STORAGE_KEY);
		} catch (e) {
			return;
		}
		var keys = [];
		try {
			var parsed = JSON.parse(raw);
			if (Array.isArray(parsed)) {
				for (var i = 0; i < parsed.length; i++) {
					var k = String(parsed[i] || '').trim();
					if (k && (typeof getCookie !== 'function' || getCookie(k) == null)) {
						keys.push(k);
					}
				}
			}
		} catch (e) {
			return;
		}
		if (keys.length === 0) return;

		injectStyles();
		for (var j = 0; j < keys.length; j++) {
			openLayerForKey(keys[j], j, keys.length);
		}
	}

	if (document.readyState === 'loading') {
		document.addEventListener('DOMContentLoaded', showPendingNoticeLayers);
	} else {
		setTimeout(showPendingNoticeLayers, 50);
	}
})();
