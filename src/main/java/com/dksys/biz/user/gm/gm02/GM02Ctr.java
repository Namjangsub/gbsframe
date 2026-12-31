package com.dksys.biz.user.gm.gm02;

import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.cmn.vo.PaginationInfo;
import com.dksys.biz.user.gm.gm02.service.GM02Svc;

@Controller
@RequestMapping("/user/gm/gm02")
public class GM02Ctr {

	@Autowired
	private GM02Svc gm02Svc;

	// 로그인 사용자 권한 컨텍스트 (소속부서 / 임원·관리자 전사열람 여부)
	@PostMapping("/selectUserAccessContext")
	public String selectUserAccessContext(@RequestBody(required = false) Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, Object> access = gm02Svc.selectUserAccessContext(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("result", access);
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	// 관리 대상 부서 목록 (GM02DEPT 공통코드 기반, 일반 사용자는 소속부서 한정)
	@PostMapping("/selectTargetDeptList")
	public String selectTargetDeptList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			List<Map<String, Object>> list = gm02Svc.selectTargetDeptList(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("result", list);
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	// 선택 연도 최신 사업계획 작성지침 조회
	@PostMapping("/selectLatestGuide")
	public String selectLatestGuide(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, Object> guide = gm02Svc.selectLatestGuide(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("result", guide);
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	// 부서별 사업계획 · 월간/6월점검 · 수정사업계획 작업현황 매트릭스 조회
	@PostMapping("/selectDeptMatrixList")
	public String selectDeptMatrixList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			List<Map<String, Object>> result = gm02Svc.selectDeptMatrixList(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("result", result);
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	// 산출물 · 첨부자료 통합 목록 조회 (페이징)
	@PostMapping("/selectPlanDocList")
	public String selectPlanDocList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			int totalCnt = gm02Svc.selectPlanDocCount(paramMap);
			PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
			model.addAttribute("paginationInfo", paginationInfo);
			List<Map<String, Object>> result = gm02Svc.selectPlanDocList(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("result", result);
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	// 산출물 단건 상세 + 첨부파일 목록 조회 (열람 권한 검증 포함)
	@PostMapping("/selectPlanDocDetail")
	public String selectPlanDocDetail(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, Object> detail = gm02Svc.selectPlanDocDetail(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("result", detail);
		} catch (IllegalStateException | IllegalArgumentException e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", "상세 조회 중 오류가 발생했습니다.");
		}
		return "jsonView";
	}

	// 부서 취합 팝업용 동일 연도·부서 개인 사업계획 목록 조회
	@PostMapping("/selectDeptIndivPlanList")
	public String selectDeptIndivPlanList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			List<Map<String, Object>> list = gm02Svc.selectDeptIndivPlanList(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("result", list);
		} catch (IllegalStateException e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", "개인 사업계획 목록 조회 중 오류가 발생했습니다.");
		}
		return "jsonView";
	}

	// 산출물 등록/수정 + 첨부파일 저장/삭제 (단일 트랜잭션 + Final Pre-Check)
	@PostMapping("/savePlanDoc")
	public String savePlanDoc(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			Map<String, Object> result = gm02Svc.savePlanDoc(paramMap, mRequest);
			model.addAttribute("resultCode", result.get("resultCode"));
			model.addAttribute("resultMessage", result.get("resultMessage"));
			model.addAttribute("planDocNo", result.get("planDocNo"));
		} catch (IllegalStateException | IllegalArgumentException e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", "저장 중 오류가 발생했습니다.");
		}
		return "jsonView";
	}

	// 산출물 삭제 (첨부파일 동시 정리 + Final Pre-Check)
	@PutMapping("/deletePlanDoc")
	public String deletePlanDoc(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, Object> result = gm02Svc.deletePlanDoc(paramMap);
			model.addAttribute("resultCode", result.get("resultCode"));
			model.addAttribute("resultMessage", result.get("resultMessage"));
		} catch (IllegalStateException | IllegalArgumentException e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", "삭제 중 오류가 발생했습니다.");
		}
		return "jsonView";
	}

	// 단일 첨부파일 다운로드 (소속부서 + 임원/관리자 열람 권한 강제 검증)
	@GetMapping("/downloadPlanFile")
	public void downloadPlanFile(
			@RequestParam("fileKey") String fileKey,
			@RequestParam(value = "userId", required = false) String userId,
			HttpServletRequest request,
			HttpServletResponse response) throws Exception {
		gm02Svc.downloadPlanFile(fileKey, userId, request, response);
	}

	// 선택/필터 산출물 일괄 ZIP 다운로드 (부서별·유형별 폴더 자동 정리)
	@PostMapping("/downloadPlanBundleZip")
	public void downloadPlanBundleZip(
			@RequestBody Map<String, Object> paramMap,
			HttpServletRequest request,
			HttpServletResponse response) throws Exception {
		gm02Svc.downloadPlanBundleZip(paramMap, request, response);
	}

	// 사업계획 작성 대상부서 관리 팝업 초기 데이터 (전체 부서 조직도 + 현재 관리 대상부서)
	@PostMapping("/selectTargetDeptManageData")
	public String selectTargetDeptManageData(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, Object> data = gm02Svc.selectTargetDeptManageData(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("result", data);
		} catch (IllegalStateException | IllegalArgumentException e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", "대상부서 조회 중 오류가 발생했습니다.");
		}
		return "jsonView";
	}

	// 사업계획 작성 대상부서 저장 (GM02DEPT 공통코드 일괄 갱신 - 관리자/임원 전용)
	@PostMapping("/saveTargetDeptList")
	public String saveTargetDeptList(@RequestBody Map<String, Object> paramMap, ModelMap model) {
		try {
			Map<String, Object> result = gm02Svc.saveTargetDeptList(paramMap);
			model.addAttribute("resultCode", result.get("resultCode"));
			model.addAttribute("resultMessage", result.get("resultMessage"));
		} catch (IllegalStateException | IllegalArgumentException e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", "대상부서 저장 중 오류가 발생했습니다.");
		}
		return "jsonView";
	}
}
