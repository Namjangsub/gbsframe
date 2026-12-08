package com.dksys.biz.user.sm.sm22;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import com.dksys.biz.user.sm.sm22.service.SM22Svc;
import com.dksys.biz.util.MessageUtils;

@Controller
@RequestMapping("/user/sm/sm22")
public class SM22Ctr {

    @Autowired
    private MessageUtils messageUtils;

    @Autowired
    private SM22Svc sm22Svc;

    /**
     * AS(유상/무상)·Spare 발주요청 기준 발주/입고/물류 체크리스트 목록 조회
     */
    @PostMapping(value = "/selectAsSpareChecklist")
    public String selectAsSpareChecklist(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        List<Map<String, Object>> resultList = sm22Svc.selectAsSpareChecklist(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }

    /**
     * 발주요청번호(REQ_NO) 기준 발주 내역 목록 조회
     */
    @PostMapping(value = "/selectOrderListByReqNo")
    public String selectOrderListByReqNo(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        List<Map<String, Object>> resultList = sm22Svc.selectOrderListByReqNo(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }

    /**
     * 발주요청번호(REQ_NO) 기준 입고 내역 목록 조회
     */
    @PostMapping(value = "/selectInListByReqNo")
    public String selectInListByReqNo(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        List<Map<String, Object>> resultList = sm22Svc.selectInListByReqNo(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }

    /**
     * 발주요청번호(REQ_NO) 기준 물류요청 내역 목록 조회
     */
    @PostMapping(value = "/selectLgistListByReqNo")
    public String selectLgistListByReqNo(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        List<Map<String, Object>> resultList = sm22Svc.selectLgistListByReqNo(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }

    /**
     * AS/Spare 물류 체크리스트 저장 (물류상태/일자/송장/담당자/비고)
     */
    @PostMapping(value = "/saveChecklist")
    public String saveChecklist(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        try {
            int savedCount = sm22Svc.saveChecklist(paramMap);
            model.addAttribute("resultCode", 200);
            model.addAttribute("savedCount", savedCount);
            model.addAttribute("resultMessage", messageUtils.getMessage("save"));
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("resultCode", 500);
            model.addAttribute("resultMessage", e.getMessage());
        } catch (Exception e) {
            model.addAttribute("resultCode", 500);
            model.addAttribute("resultMessage", "체크리스트 저장 중 오류가 발생했습니다. 입력값을 확인하거나 관리자에게 문의해 주세요.");
        }
        return "jsonView";
    }
}
