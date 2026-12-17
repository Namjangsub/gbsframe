/**
 * 문제 / 요인별 발주요청서 진행단계 스텝퍼 뱃지 공통 헬퍼
 * - 대상: WB2401P01.html, WB2401P11.html, QM0101P01.html, QM0101P03.html
 * - 이전 완료 단계(✓), 현재 진행 단계(● 강조색), 미진행 단계(테두리)를 헤더 우측에 한 줄로 표시한다.
 */
(function (window) {
	if (window.renderIssueStsStepper) return;

	function injectStepperStyle() {
		if (document.getElementById("issueStsStepperStyle")) return;
		var style = document.createElement("style");
		style.id = "issueStsStepperStyle";
		style.textContent = ""
			+ ".popup_area .tit_contents.has-sts-stepper { display: flex; align-items: center; justify-content: space-between; gap: 10px; }\n"
			+ ".popup_area .tit_contents.has-sts-stepper h4.tit { flex: 1 1 auto; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }\n"
			+ ".iss-sts-stepper { flex: 0 0 auto; display: inline-flex; align-items: center; gap: 3px; white-space: nowrap; }\n"
			+ ".iss-sts-stepper .iss-step-pill { display: inline-flex; align-items: center; padding: 2px 8px; border-radius: 3px; font-size: 11px; line-height: 1.35; letter-spacing: -0.2px; }\n"
			+ ".iss-sts-stepper .iss-step-pill.is-done { background: rgba(255, 255, 255, 0.22); color: #e2e8f0; font-weight: 500; }\n"
			+ ".iss-sts-stepper .iss-step-pill.is-current { color: #ffffff; font-weight: 700; box-shadow: 0 0 0 1px rgba(255, 255, 255, 0.75); }\n"
			+ ".iss-sts-stepper .iss-step-pill.is-todo { background: transparent; border: 1px solid rgba(255, 255, 255, 0.28); color: rgba(255, 255, 255, 0.55); font-weight: 400; }\n"
			+ ".iss-sts-stepper .iss-step-arrow { color: rgba(255, 255, 255, 0.45); font-size: 12px; font-weight: bold; margin: 0 1px; line-height: 1; }\n";
		(document.head || document.documentElement).appendChild(style);
	}

	function escapeStepText(str) {
		return String(str || "")
			.replace(/&/g, "&amp;")
			.replace(/</g, "&lt;")
			.replace(/>/g, "&gt;")
			.replace(/"/g, "&quot;");
	}

	window.renderIssueStsStepper = function ($container, opts) {
		injectStepperStyle();
		if (!$container || !$container.length) return;
		var o = opts || {};
		var mode = o.mode || "ISSUE";
		var isNew = Boolean(o.isNew);
		var newLabel = o.newLabel || (mode === "QM_RSLT" ? "결과 신규등록" : "신규등록");

		if (isNew) {
			$container.html(
				'<span class="iss-step-pill is-current" style="background:#337ab7;">● ' + escapeStepText(newLabel) + '</span>'
			);
			return;
		}

		var issSts = String(o.issSts || "").trim();
		var reqNo = String(o.reqNo || "").trim();
		var reqSt = String(o.reqSt || "").trim();
		var sameTimeResult = String(o.sameTimeResult || "").trim();
		var rsltYn = String(o.rsltYn || "").trim();
		var rsltNo = String(o.rsltNo || "").trim();
		var hasLinkedIssue = Boolean(o.hasLinkedIssue);
		var isReqFlow = Boolean(reqNo) || mode === "QM_REQ" || mode === "QM_RSLT";

		var steps = [];
		var activeKey = "";

		if (isReqFlow) {
			if (mode === "ISSUE" || hasLinkedIssue) {
				steps.push({ key: "RECV", label: "문제접수", color: "#d9534f" });
			}
			steps.push({ key: "REQ", label: "발주요청 진행", color: "#2e8b57" });
			steps.push({ key: "RSLT", label: "발주요청결과 진행", color: "#0d9488" });
			steps.push({ key: "DONE", label: "발주요청결과 완료", color: "#2563eb" });

			var hasReqResult = (sameTimeResult === "Y" || rsltYn === "Y" || rsltNo !== "" || mode === "QM_RSLT");
			if (reqSt === "REQST03") {
				activeKey = "DONE";
			} else if (hasReqResult) {
				activeKey = "RSLT";
			} else {
				activeKey = "REQ";
			}
		} else {
			steps = [
				{ key: "RECV", label: "접수", color: "#d9534f" },
				{ key: "PROC", label: "문제처리 진행", color: "#f0ad4e" },
				{ key: "DONE", label: "문제조치 완료", color: "#2563eb" }
			];
			if (issSts === "ISSSTS03") {
				activeKey = "DONE";
			} else if (issSts === "ISSSTS02" || issSts === "ISSSTS04") {
				activeKey = "PROC";
			} else {
				activeKey = "RECV";
			}
		}

		var activeIdx = 0;
		for (var i = 0; i < steps.length; i++) {
			if (steps[i].key === activeKey) {
				activeIdx = i;
				break;
			}
		}

		var html = "";
		for (var j = 0; j < steps.length; j++) {
			if (j > 0) {
				html += '<span class="iss-step-arrow">›</span>';
			}
			var st = steps[j];
			if (j < activeIdx) {
				html += '<span class="iss-step-pill is-done">✓ ' + escapeStepText(st.label) + '</span>';
			} else if (j === activeIdx) {
				html += '<span class="iss-step-pill is-current" style="background:' + st.color + ';">● ' + escapeStepText(st.label) + '</span>';
			} else {
				html += '<span class="iss-step-pill is-todo">' + escapeStepText(st.label) + '</span>';
			}
		}

		$container.html(html);
	};
})(window);
