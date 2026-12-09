package com.dksys.biz.user.sv.sv01;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import com.dksys.biz.user.sv.sv01.service.SV01Svc;
import com.dksys.biz.util.MessageUtils;

@Controller
@RequestMapping("/user/sv/sv01")
public class SV01Ctr {

    @Autowired
    MessageUtils messageUtils;

    @Autowired
    SV01Svc sv01Svc;

    /** 설문 마스터 목록 조회 */
    @PostMapping(value = "/selectSurveyList")
    public String selectSurveyList(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        List<Map<String, Object>> result = sv01Svc.selectSurveyList(paramMap);
        model.addAttribute("result", result);
        return "jsonView";
    }

    /** 설문 폼 데이터 + 선택지 + 본인 참여 여부 조회 */
    @PostMapping(value = "/selectSurveyFormData")
    public String selectSurveyFormData(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        enforceAuthenticatedUserId(paramMap);
        Map<String, Object> result = sv01Svc.selectSurveyFormData(paramMap);
        model.addAttribute("result", result);
        return "jsonView";
    }

    /** 설문 익명 응답 제출 */
    @PostMapping(value = "/submitSurveyResponse")
    public String submitSurveyResponse(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        try {
            enforceAuthenticatedUserId(paramMap);
            int affected = sv01Svc.submitSurveyResponse(paramMap);
            if (affected > 0) {
                boolean isAnon = "Y".equals(String.valueOf(paramMap.get("resolvedAnonYn")));
                model.addAttribute("resultCode", 200);
                model.addAttribute("resultMessage", isAnon
                        ? "설문 응답이 익명으로 안전하게 제출되었습니다. 참여해 주셔서 감사합니다."
                        : "설문 응답이 안전하게 제출되었습니다. 참여해 주셔서 감사합니다.");
            } else {
                model.addAttribute("resultCode", 500);
                model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
            }
        } catch (Exception e) {
            model.addAttribute("resultCode", 500);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }

    /** 설문 설정 저장 (신규/수정) */
    @PostMapping(value = "/saveSurveyConfig")
    public String saveSurveyConfig(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        try {
            enforceAuthenticatedUserId(paramMap);
            Map<String, Object> saved = sv01Svc.saveSurveyConfig(paramMap);
            int affected = saved.get("affected") instanceof Number ? ((Number) saved.get("affected")).intValue() : 0;
            if (affected > 0) {
                model.addAttribute("resultCode", 200);
                model.addAttribute("resultMessage", messageUtils.getMessage("save"));
                model.addAttribute("surveyId", saved.get("surveyId"));
            } else {
                model.addAttribute("resultCode", 500);
                model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
            }
        } catch (Exception e) {
            model.addAttribute("resultCode", 500);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }

    /** 설문 진행 상태 변경 (OPEN / CLOSED) */
    @PostMapping(value = "/updateSurveyStatus")
    public String updateSurveyStatus(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        try {
            enforceAuthenticatedUserId(paramMap);
            int affected = sv01Svc.updateSurveyStatus(paramMap);
            if (affected > 0) {
                model.addAttribute("resultCode", 200);
                model.addAttribute("resultMessage", messageUtils.getMessage("update"));
            } else {
                model.addAttribute("resultCode", 500);
                model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
            }
        } catch (Exception e) {
            model.addAttribute("resultCode", 500);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }

    /** 설문 결과 통계 / 교차분석 / 서술형 목록 조회 */
    @PostMapping(value = "/selectSurveyAnalytics")
    public String selectSurveyAnalytics(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        Map<String, Object> result = sv01Svc.selectSurveyAnalytics(paramMap);
        model.addAttribute("result", result);
        return "jsonView";
    }

    /** 설문 대상자 지정 및 참여 여부 현황 조회 */
    @PostMapping(value = "/selectSurveyTargetList")
    public String selectSurveyTargetList(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        Map<String, Object> result = sv01Svc.selectSurveyTargetList(paramMap);
        model.addAttribute("result", result);
        return "jsonView";
    }

    /** 대상자 추가용 사내 재직 임직원 후보 목록 조회 */
    @PostMapping(value = "/selectCandidateUserList")
    public String selectCandidateUserList(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        List<Map<String, Object>> result = sv01Svc.selectCandidateUserList(paramMap);
        model.addAttribute("result", result);
        return "jsonView";
    }

    /** 설문 대상자 일괄 지정 (전체/부서/선택 사원) */
    @PostMapping(value = "/addSurveyTargets")
    public String addSurveyTargets(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        try {
            enforceAuthenticatedUserId(paramMap);
            Map<String, Object> res = sv01Svc.addSurveyTargets(paramMap);
            int added = res.get("addedCount") instanceof Number ? ((Number) res.get("addedCount")).intValue() : 0;
            model.addAttribute("resultCode", 200);
            model.addAttribute("resultMessage", added > 0
                    ? ("설문 대상자 " + added + "명이 추가되었습니다.")
                    : "이미 등록된 대상자입니다. (신규 추가 0명)");
            model.addAttribute("result", res);
        } catch (Exception e) {
            model.addAttribute("resultCode", 500);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }

    /** 설문 대상자 제외 (미참여자만 허용) */
    @PostMapping(value = "/deleteSurveyTargets")
    public String deleteSurveyTargets(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        try {
            enforceAuthenticatedUserId(paramMap);
            int deleted = sv01Svc.deleteSurveyTargets(paramMap);
            if (deleted > 0) {
                model.addAttribute("resultCode", 200);
                model.addAttribute("resultMessage", "선택한 대상자 " + deleted + "명이 제외되었습니다.");
            } else {
                model.addAttribute("resultCode", 500);
                model.addAttribute("resultMessage", "제외할 대상자를 찾지 못했습니다.");
            }
        } catch (Exception e) {
            model.addAttribute("resultCode", 500);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }

    /** 선택 설문 대상자 일괄 카카오톡 알림톡 발송 */
    @PostMapping(value = "/sendSurveyKakao")
    public String sendSurveyKakao(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        try {
            enforceAuthenticatedUserId(paramMap);
            Map<String, Object> res = sv01Svc.sendSurveyKakao(paramMap);
            int successCnt = res.get("successCount") instanceof Number ? ((Number) res.get("successCount")).intValue() : 0;
            int failCnt = res.get("failCount") instanceof Number ? ((Number) res.get("failCount")).intValue() : 0;
            int noTelCnt = res.get("noTelCount") instanceof Number ? ((Number) res.get("noTelCount")).intValue() : 0;
            boolean dryRun = Boolean.TRUE.equals(res.get("dryRun"));

            StringBuilder msg = new StringBuilder();
            if (dryRun) {
                msg.append("[테스트 모드(kakaoSend=false) — 발송 이력만 기록]\n");
            }
            msg.append("카카오톡 발송 처리 완료: 성공 ").append(successCnt).append("건");
            if (noTelCnt > 0) {
                msg.append(" / 연락처 미등록 ").append(noTelCnt).append("건");
            }
            if (failCnt > 0) {
                msg.append(" / 실패 ").append(failCnt).append("건");
            }

            model.addAttribute("resultCode", successCnt > 0 ? 200 : 500);
            model.addAttribute("resultMessage", msg.toString());
            model.addAttribute("result", res);
        } catch (Exception e) {
            model.addAttribute("resultCode", 500);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }

    /**
     * JWT 인증 주체(SecurityContext)에서 로그인 사번을 우선 확보하여
     * 대리 제출 및 클라이언트 파라미터 변조를 방지한다.
     */
    private void enforceAuthenticatedUserId(Map<String, Object> paramMap) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null
                && !"anonymousUser".equals(auth.getName())) {
            paramMap.put("userId", auth.getName());
        }
    }
}
