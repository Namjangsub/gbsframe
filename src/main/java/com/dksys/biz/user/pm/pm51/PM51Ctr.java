package com.dksys.biz.user.pm.pm51;

import java.util.List;
import java.util.Map;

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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.dksys.biz.cmn.vo.PaginationInfo;
import com.dksys.biz.user.pm.pm51.service.PM51Svc;
import com.dksys.biz.util.MessageUtils;

@Controller
@RequestMapping("/user/pm/pm51")
public class PM51Ctr {

	private final Logger logger = LoggerFactory.getLogger(getClass());

	@Autowired
	MessageUtils messageUtils;

	@Autowired
	PM51Svc pm51Svc;

	// TB_WB20M03 채번(SELECT MAX(TODO_KEY)+1)이 커밋 전 타 요청과 겹쳐 PK 대기/교착되는 것을 막기 위해
	// @Transactional 경계 밖(Controller)에서 결재선 등록 포함 저장 요청을 직렬화한다.
	private static final Object WB20_WRITE_LOCK = new Object();

	@PostMapping("/selectTripReqList")
	public String selectTripReqList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		int totalCnt = pm51Svc.selectTripReqListCount(paramMap);
		PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
		model.addAttribute("paginationInfo", paginationInfo);
		List<Map<String, String>> result = pm51Svc.selectTripReqList(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/selectTripStatusList")
	public String selectTripStatusList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		int totalCnt = pm51Svc.selectTripStatusListCount(paramMap);
		PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
		model.addAttribute("paginationInfo", paginationInfo);
		List<Map<String, String>> result = pm51Svc.selectTripStatusList(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/selectTripReqDtl")
	public String selectTripReqDtl(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, Object> result = pm51Svc.selectTripReqDtl(paramMap);
			model.addAttribute("result", result);
			model.addAttribute("resultCode", 200);
		} catch (Exception e) {
			logger.error("출장신청서 상세 조회 오류: paramMap={}", paramMap, e);
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : e.toString());
		}
		return "jsonView";
	}

	@PostMapping("/insertTripReq")
	public String insertTripReq(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			int saved;
			synchronized (WB20_WRITE_LOCK) {
				saved = pm51Svc.insertTripReq(paramMap, mRequest);
			}
			if (saved != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
				model.addAttribute("tripReqNo", paramMap.get("tripReqNo"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/updateTripReq")
	public String updateTripReq(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			int saved;
			synchronized (WB20_WRITE_LOCK) {
				saved = pm51Svc.updateTripReq(paramMap, mRequest);
			}
			if (saved != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/insertTripReqChg")
	public String insertTripReqChg(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			if (pm51Svc.insertTripReqChg(paramMap, mRequest) != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
			} else { model.addAttribute("resultCode", 500); model.addAttribute("resultMessage", messageUtils.getMessage("fail")); }
		} catch (Exception e) { model.addAttribute("resultCode", 900); model.addAttribute("resultMessage", e.getMessage()); }
		return "jsonView";
	}

	@PutMapping("/deleteTripReq")
	public String deleteTripReq(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			if (pm51Svc.deleteTripReq(paramMap) >= 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("delete"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PutMapping("/updateTripReqPayDone")
	public String updateTripReqPayDone(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			if (pm51Svc.updateTripReqPayDone(paramMap) != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PutMapping("/updateTripReqPayCancel")
	public String updateTripReqPayCancel(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			if (pm51Svc.updateTripReqPayCancel(paramMap) != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/selectSignResUserlstInit")
	public String selectSignResUserlstInit(@RequestBody Map<String, String> paramMap, ModelMap model) {
		List<Map<String, String>> result = pm51Svc.selectSignResUserlstInit(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/selectTripDateOverlapList")
	public String selectTripDateOverlapList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		List<Map<String, String>> result = pm51Svc.selectTripDateOverlapList(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/selectTripScheduleByMonth")
	public String selectTripScheduleByMonth(@RequestBody Map<String, String> paramMap, ModelMap model) {
		List<Map<String, String>> result = pm51Svc.selectTripScheduleByMonth(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/selectTripRptList")
	public String selectTripRptList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		int totalCnt = pm51Svc.selectTripRptListCount(paramMap);
		PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
		model.addAttribute("paginationInfo", paginationInfo);
		List<Map<String, String>> result = pm51Svc.selectTripRptList(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/selectTripReqForRpt")
	public String selectTripReqForRpt(@RequestBody Map<String, String> paramMap, ModelMap model) {
		List<Map<String, String>> result = pm51Svc.selectTripReqForRpt(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/selectTripRptDtl")
	public String selectTripRptDtl(@RequestBody Map<String, String> paramMap, ModelMap model) {
		Map<String, Object> result = pm51Svc.selectTripRptDtl(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/selectTripRptPaySummary")
	public String selectTripRptPaySummary(@RequestBody Map<String, String> paramMap, ModelMap model) {
		Map<String, Object> result = pm51Svc.selectTripRptPaySummary(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/insertTripRpt")
	public String insertTripRpt(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			int saved;
			synchronized (WB20_WRITE_LOCK) {
				saved = pm51Svc.insertTripRpt(paramMap, mRequest);
			}
			if (saved != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
				model.addAttribute("tripRptNo", paramMap.get("tripRptNo"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/updateTripRpt")
	public String updateTripRpt(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			int saved;
			synchronized (WB20_WRITE_LOCK) {
				saved = pm51Svc.updateTripRpt(paramMap, mRequest);
			}
			if (saved != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PutMapping("/deleteTripRpt")
	public String deleteTripRpt(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			if (pm51Svc.deleteTripRpt(paramMap) >= 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("delete"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PutMapping("/updateTripRptPayCancel")
	public String updateTripRptPayCancel(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			if (pm51Svc.updateTripRptPayCancel(paramMap) != 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/updateTripRptMngEval")
	public String updateTripRptMngEval(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			pm51Svc.updateTripRptMngEval(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", messageUtils.getMessage("save"));
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/updateTripReqSalesInfo")
	public String updateTripReqSalesInfo(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			pm51Svc.updateTripReqSalesInfo(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", messageUtils.getMessage("save"));
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/selectTripExpenseStatusList")
	public String selectTripExpenseStatusList(@RequestBody Map<String, Object> paramMap, ModelMap model) {
		List<Map<String, Object>> result = pm51Svc.selectTripExpenseStatusList(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/updateTripExpenseStatus")
	public String updateTripExpenseStatus(@RequestBody Map<String, Object> paramMap, ModelMap model) {
		try {
			int result = pm51Svc.updateTripExpenseStatus(paramMap);
			if (result > 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/updateTripRptAcctSettle")
	public String updateTripRptAcctSettle(@RequestBody Map<String, Object> paramMap, ModelMap model) {
		try {
			int result = pm51Svc.updateTripRptAcctSettle(paramMap);
			if (result > 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", messageUtils.getMessage("save"));
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/approveTripRptApprovalLine")
	public String approveTripRptApprovalLine(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, Object> result = pm51Svc.approveTripRptApprovalLine(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", "결재 승인되었습니다.");
			model.addAttribute("result", result);
		} catch (Exception e) {
			model.addAttribute("resultCode", 900);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/selectSalesCodeWbsSchedule")
	public String selectSalesCodeWbsSchedule(@RequestBody Map<String, String> paramMap, ModelMap model) {
		Map<String, String> result = pm51Svc.selectSalesCodeWbsSchedule(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	@PostMapping("/selectTrnContractList")
	public String selectTrnContractList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		List<Map<String, String>> result = pm51Svc.selectTrnContractList(paramMap);
		model.addAttribute("result", result);
		return "jsonView";
	}

	// =========================================================================
	// 항공권 신청·발권 및 비용관리 (PM5104)
	// =========================================================================

	@PostMapping("/selectAirTicketList")
	public String selectAirTicketList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			int totalCnt = pm51Svc.selectAirTicketListCount(paramMap);
			PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
			model.addAttribute("paginationInfo", paginationInfo);
			List<Map<String, String>> result = pm51Svc.selectAirTicketList(paramMap);
			model.addAttribute("result", result);
			model.addAttribute("resultCode", 200);
		} catch (Exception e) {
			logger.error("항공권 관리대장 조회 오류", e);
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : "조회 중 오류가 발생했습니다.");
		}
		return "jsonView";
	}

	@PostMapping("/selectAirTicketListByTripReq")
	public String selectAirTicketListByTripReq(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			List<Map<String, String>> result = pm51Svc.selectAirTicketListByTripReq(paramMap);
			model.addAttribute("result", result);
			model.addAttribute("resultCode", 200);
		} catch (Exception e) {
			logger.warn("출장신청서 연계 항공권 조회 예외: {}", e.getMessage());
			model.addAttribute("result", java.util.Collections.emptyList());
			model.addAttribute("resultCode", 200);
		}
		return "jsonView";
	}

	@PostMapping("/selectAirTicketDtl")
	public String selectAirTicketDtl(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, Object> result = pm51Svc.selectAirTicketDtl(paramMap);
			model.addAttribute("result", result);
			model.addAttribute("resultCode", 200);
		} catch (Exception e) {
			logger.error("항공권 상세 조회 오류", e);
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : "상세 조회 중 오류가 발생했습니다.");
		}
		return "jsonView";
	}

	@PostMapping("/selectNextAirIssueNo")
	public String selectNextAirIssueNo(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			String issueNo = pm51Svc.selectNextAirIssueNo(paramMap);
			model.addAttribute("issueNo", issueNo);
			model.addAttribute("resultCode", 200);
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage());
		}
		return "jsonView";
	}

	@PostMapping("/saveAirTicketReq")
	public String saveAirTicketReq(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			Map<String, Object> saved = pm51Svc.saveAirTicketReq(paramMap, mRequest);
			// DB 트랜잭션 커밋 완료 후 알림톡 발송 (외부 발송 오류가 DB 저장을 롤백시키지 않도록 분리)
			pm51Svc.sendAirTicketKakaoAlert(saved);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", "항공권 발권 요청이 저장되었습니다.");
			model.addAttribute("airReqNo", saved.get("airReqNo"));
		} catch (Exception e) {
			logger.error("항공권 발권 요청 저장 오류", e);
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	@PostMapping("/saveAirTicketIssue")
	public String saveAirTicketIssue(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			Map<String, Object> saved = pm51Svc.saveAirTicketIssue(paramMap, mRequest);
			// 발권완료 시 요청자에게 알림톡 발송
			pm51Svc.sendAirTicketKakaoAlert(saved);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", "AIRSTS03".equals(saved.get("reqStsCd"))
					? "항공권 발권완료 처리되었습니다." : "항공권 발권·비용 내역이 저장되었습니다.");
			model.addAttribute("airReqNo", saved.get("airReqNo"));
			model.addAttribute("issueNo", saved.get("issueNo"));
		} catch (Exception e) {
			logger.error("항공권 발권/비용 저장 오류", e);
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	@PutMapping("/cancelAirTicketReq")
	public String cancelAirTicketReq(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, Object> cancelled = pm51Svc.cancelAirTicketReq(paramMap);
			int updated = cancelled != null && cancelled.get("updated") instanceof Number
					? ((Number) cancelled.get("updated")).intValue() : 0;
			if (updated > 0) {
				// DB 트랜잭션 커밋 완료 후 취소 알림톡 발송
				pm51Svc.sendAirTicketKakaoAlert(cancelled);
				boolean isPartial = "Y".equals(String.valueOf(cancelled.getOrDefault("partialCancelYn", "N")));
				int offsetCnt = cancelled.get("offsetCount") instanceof Number
						? ((Number) cancelled.get("offsetCount")).intValue() : 0;
				String baseMsg = isPartial
						? "선택한 탑승자의 항공권 부분 취소가 처리되었습니다."
						: "항공권 신청이 취소되었습니다.";
				if (offsetCnt > 0) {
					baseMsg += " (취소 상계행 " + offsetCnt + "건 자동 생성)";
				}
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", baseMsg);
				model.addAttribute("offsetCount", offsetCnt);
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", "취소 대상 항공권 신청을 찾을 수 없습니다.");
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	@PutMapping("/deleteAirTicketReq")
	public String deleteAirTicketReq(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			int deleted = pm51Svc.deleteAirTicketReq(paramMap);
			if (deleted > 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", "항공권 발권요청서가 삭제되었습니다.");
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", "삭제 대상 항공권 발권요청서를 찾을 수 없습니다.");
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	@PostMapping("/selectAirTicketMemo")
	public String selectAirTicketMemo(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			Map<String, String> result = pm51Svc.selectAirTicketMemo(paramMap);
			model.addAttribute("result", result);
			model.addAttribute("resultCode", 200);
		} catch (Exception e) {
			logger.warn("항공권 참고 메모 조회 예외: {}", e.getMessage());
			model.addAttribute("result", null);
			model.addAttribute("resultCode", 200);
		}
		return "jsonView";
	}

	@PostMapping("/saveAirTicketMemo")
	public String saveAirTicketMemo(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			pm51Svc.saveAirTicketMemo(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", "항공권 참고 메모가 저장되었습니다.");
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	@PostMapping("/selectPassportVisaList")
	public String selectPassportVisaList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			List<Map<String, String>> result = pm51Svc.selectPassportVisaList(paramMap);
			model.addAttribute("result", result);
			model.addAttribute("resultCode", 200);
		} catch (Exception e) {
			logger.warn("여권/비자 목록 조회 예외: {}", e.getMessage());
			model.addAttribute("result", java.util.Collections.emptyList());
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	@PostMapping("/savePassportVisaList")
	public String savePassportVisaList(@RequestBody Map<String, Object> paramMap, ModelMap model) {
		try {
			int saved = pm51Svc.savePassportVisaList(paramMap);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", "여권/비자 정보 " + saved + "건이 저장되었습니다.");
			model.addAttribute("savedCount", saved);
			if (paramMap != null && paramMap.get("_savedUserIds") != null) {
				model.addAttribute("savedUserIds", paramMap.get("_savedUserIds"));
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	@PostMapping("/savePassportVisaImages")
	public String savePassportVisaImages(@RequestParam Map<String, String> paramMap, MultipartHttpServletRequest mRequest, ModelMap model) {
		try {
			Map<String, Object> res = pm51Svc.savePassportVisaImages(paramMap, mRequest);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", "여권/비자 이미지가 저장되었습니다.");
			model.addAttribute("result", res);
		} catch (Exception e) {
			logger.error("여권/비자 이미지 저장 오류", e);
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

	@GetMapping("/viewPassportVisaImage")
	public void viewPassportVisaImage(@RequestParam("fileKey") String fileKey,
			@RequestParam(value = "userId", required = false) String userId,
			javax.servlet.http.HttpServletResponse response) throws Exception {
		try {
			Map<String, String> info = pm51Svc.selectPassportVisaImageFile(fileKey, userId);
			if (info == null || info.get("filePath") == null || info.get("fileName") == null) {
				response.setStatus(javax.servlet.http.HttpServletResponse.SC_NOT_FOUND);
				return;
			}
			String basePath = info.get("filePath");
			String fName = info.get("fileName");
			String saveName = fileKey.trim() + "_" + fName;
			java.io.File target = new java.io.File(basePath, saveName);
			if (!target.exists() || !target.isFile()) {
				target = new java.io.File(basePath, fName);
			}
			if (!target.exists() || !target.isFile()) {
				response.setStatus(javax.servlet.http.HttpServletResponse.SC_NOT_FOUND);
				return;
			}
			String lower = fName.toLowerCase();
			String contentType = "application/octet-stream";
			if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) contentType = "image/jpeg";
			else if (lower.endsWith(".png")) contentType = "image/png";
			else if (lower.endsWith(".gif")) contentType = "image/gif";
			else if (lower.endsWith(".webp")) contentType = "image/webp";
			else if (lower.endsWith(".bmp")) contentType = "image/bmp";
			else if (lower.endsWith(".heic") || lower.endsWith(".heif")) contentType = "image/heic";
			else if (lower.endsWith(".pdf")) contentType = "application/pdf";
			response.setContentType(contentType);
			response.setContentLengthLong(target.length());
			String encodedName = java.net.URLEncoder.encode(fName, "UTF-8").replaceAll("\\+", "%20");
			response.setHeader("Content-Disposition", "inline; filename*=UTF-8''" + encodedName);
			response.setHeader("Cache-Control", "private, max-age=300");
			try (java.io.InputStream in = new java.io.FileInputStream(target);
					java.io.OutputStream out = response.getOutputStream()) {
				org.springframework.util.StreamUtils.copy(in, out);
				out.flush();
			}
		} catch (Exception e) {
			logger.warn("여권/비자 이미지 조회 오류: fileKey={}, msg={}", fileKey, e.getMessage());
			response.setStatus(javax.servlet.http.HttpServletResponse.SC_FORBIDDEN);
		}
	}

	@PutMapping("/deletePassportVisa")
	public String deletePassportVisa(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			int deleted = pm51Svc.deletePassportVisa(paramMap);
			if (deleted > 0) {
				model.addAttribute("resultCode", 200);
				model.addAttribute("resultMessage", "여권/비자 정보가 삭제되었습니다.");
			} else {
				model.addAttribute("resultCode", 500);
				model.addAttribute("resultMessage", "삭제할 여권/비자 정보를 찾을 수 없습니다.");
			}
		} catch (Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}

}
