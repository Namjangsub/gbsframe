package com.dksys.biz.user.cr.cr06;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.cmn.vo.PaginationInfo;
import com.dksys.biz.user.cr.cr06.service.CR06Svc;
import com.dksys.biz.util.MessageUtils;

@Controller
@RequestMapping("/user/cr/cr06")
public class CR06Ctr {

	private static final Logger logger = LoggerFactory.getLogger(CR06Ctr.class);

	@Autowired
	MessageUtils messageUtils;

	@Autowired
	CR06Svc cr06Svc;

	// 리스트 조회
	@PostMapping(value = "/grid1_selectList")
	public String grid1_selectList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		int totalCnt = cr06Svc.grid1_selectCount(paramMap);
		PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
		model.addAttribute("paginationInfo", paginationInfo);
		List<Map<String, String>> result = cr06Svc.grid1_selectList(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	// 팝업 일괄등록 대상 조회
	@PostMapping(value = "/select_insert_target_modal")
	public String select_insert_target_modal(@RequestBody Map<String, String> paramMap, ModelMap model) {
		List<Map<String, Object>> result = cr06Svc.select_insert_target_modal(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	// 상세 마스터 조회
	@PostMapping(value = "/select_cr06_Info")
	public String select_cr06_Info(@RequestBody Map<String, String> paramMap, ModelMap model) {
		Map<String, Object> result = cr06Svc.select_cr06_Info(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	// 상세 그리드 조회
	@PostMapping(value = "/select_cr06_Info_Dtl")
	public String select_cr06_Info_Dtl(@RequestBody Map<String, String> paramMap, ModelMap model) {
		List<Map<String, Object>> result = cr06Svc.select_cr06_Info_Dtl(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	// 계좌번호 조회
	@PostMapping(value = "/selectBkacCd")
	public String selectBkacCd(@RequestBody Map<String, String> paramMap, ModelMap model) {
		List<Map<String, Object>> result = cr06Svc.selectBkacCd(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	// 일괄 등록
	@PostMapping(value = "/insert_cr06")
	public String insert_cr06(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			Map<String, Object> result = cr06Svc.insert_cr06(paramMap, mRequest);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", result.get("resultMessage"));
			model.addAttribute("result", result);
		} catch (IllegalArgumentException | IllegalStateException e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		} catch (Exception e) {
			logger.error("CR06 일괄등록 중 오류 발생", e);
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	// 일괄 수정
	@PostMapping(value = "/update_cr06")
	public String update_cr06(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			if (cr06Svc.update_cr06(paramMap, mRequest) != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("update"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		} catch (Exception e) {
			logger.error("CR06 일괄수정 중 오류 발생", e);
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	// 일괄 삭제
	@PutMapping(value = "/delete_cr06")
	public String delete_cr06(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			if (cr06Svc.delete_cr06(paramMap) != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("delete"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		} catch (Exception e) {
			logger.error("CR06 일괄삭제 중 오류 발생", e);
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}
}
