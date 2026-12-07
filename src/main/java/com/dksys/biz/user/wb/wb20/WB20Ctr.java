package com.dksys.biz.user.wb.wb20;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.dksys.biz.cmn.vo.PaginationInfo;
import com.dksys.biz.user.wb.wb20.service.WB20Svc;
import com.dksys.biz.util.MessageUtils;
import com.dksys.biz.util.SenderNameResolver;

@Controller
@Transactional(rollbackFor = Exception.class)
@RequestMapping("/user/wb/wb20")
public class WB20Ctr {

	private Logger logger = LoggerFactory.getLogger(WB20Ctr.class);

	@Autowired
	MessageUtils messageUtils;

    @Autowired
    WB20Svc wb20Svc;

    @Autowired
    private com.dksys.biz.user.wb.wb20.service.SseNotificationService sseNotificationService;

    @Autowired
    SenderNameResolver senderNameResolver;

    //<!-- WBS 일정계획 등록 메인 화면 조회 리스트  -->
	  @PostMapping(value = "/selectToDoList")
	  public String selectToDoList(@RequestBody Map<String, String> paramMap, ModelMap model) {

		  int totalCnt = wb20Svc.selectToDoCount(paramMap);
		  PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
		  model.addAttribute("paginationInfo", paginationInfo);

  		  List<Map<String, String>> resultList = wb20Svc.selectToDoList(paramMap);
		  model.addAttribute("resultList", resultList);
		  return "jsonView";


	  }

	  @PostMapping(value = "/selectToDoCountGrouped")
	  public String selectToDoCountGrouped(@RequestBody Map<String, String> paramMap, ModelMap model) {
		  Map<String, Integer> countMap = wb20Svc.selectToDoCountGrouped(paramMap);
		  model.addAttribute("result", countMap);
		  return "jsonView";
	  }

	  /**
	   * SSE 결재/공유 건수 실시간 스트리밍 엔드포인트
	   * - 브라우저(EventSource)가 구독 요청 시 연결 유지 및 실시간 이벤트 스트리밍 제공
	   */
	  @org.springframework.web.bind.annotation.GetMapping(value = "/sseTodoCount", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
	  public org.springframework.web.servlet.mvc.method.annotation.SseEmitter sseTodoCount(
			  @RequestParam(value = "userId", required = true) String userId,
			  @RequestParam(value = "coCd", required = false, defaultValue = "GUN") String coCd) {
		  return sseNotificationService.subscribe(userId, coCd);
	  }

	  @PostMapping(value = "/M08selectToDoList")
	  public String M08selectToDoList(@RequestBody Map<String, String> paramMap, ModelMap model) {
		  String recordCntStr = paramMap.get("recordCnt");
		  int recordCnt = 20;
		  if (recordCntStr != null && !recordCntStr.isEmpty()) {
			  try {
				  recordCnt = Integer.parseInt(recordCntStr);
			  } catch (NumberFormatException e) {
				  recordCnt = 20;
			  }
		  }

		  // 모바일 M08 전체 조회(recordCnt >= 99999) 시 불필요한 COUNT 쿼리 중복 실행을 배제하여 1회 왕복으로 단축
		  if (recordCnt >= 99999) {
			  paramMap.put("firstIndex", "1");
			  paramMap.put("lastIndex", String.valueOf(recordCnt));
			  List<Map<String, String>> resultList = wb20Svc.M08selectToDoList(paramMap);
			  PaginationInfo paginationInfo = new PaginationInfo(paramMap, resultList != null ? resultList.size() : 0);
			  model.addAttribute("paginationInfo", paginationInfo);
			  model.addAttribute("resultList", resultList);
		  } else {
			  int totalCnt = wb20Svc.M08selectToDoCount(paramMap);
			  PaginationInfo paginationInfo = new PaginationInfo(paramMap, totalCnt);
			  model.addAttribute("paginationInfo", paginationInfo);
			  List<Map<String, String>> resultList = wb20Svc.M08selectToDoList(paramMap);
			  model.addAttribute("resultList", resultList);
		  }
		  return "jsonView";
	  }

	  @PutMapping(value = "/toDoCfDtUpdate")
      public String toDoCfDtUpdate(@RequestParam Map<String, String> paramMap, ModelMap model) {
		wb20Svc.toDoCfDtUpdate(paramMap);
    	model.addAttribute("resultCode", 200);
    	model.addAttribute("resultMessage", messageUtils.getMessage("update"));
    	try {
    		// 공유 확인 시 본인의 미확인 카운트 즉시 갱신
    		String usrId = paramMap.get("usrId");
    		String coCd = paramMap.get("coCd");
    		if (usrId != null && !usrId.isEmpty()) {
    			sseNotificationService.triggerCountUpdate(coCd, usrId);
    		}
    	} catch (Exception ignored) {}
    	return "jsonView";
      }

	  @PostMapping(value = "/toDoMindMapApprovalCancel")
      public String toDoMindMapApprovalCancel(@RequestBody Map<String, String> paramMap, ModelMap model) {
		wb20Svc.toDoMindMapApprovalCancel(paramMap);
    	model.addAttribute("resultCode", 200);
    	model.addAttribute("resultMessage", messageUtils.getMessage("update"));
    	return "jsonView";
      }

	  @PutMapping(value = "/updateRsltsApproval")
      public String updateRsltsApproval(@RequestParam Map<String, String> paramMap, ModelMap model) {
		wb20Svc.updateRsltsApproval(paramMap);
    	model.addAttribute("resultCode", 200);
    	model.addAttribute("resultMessage", messageUtils.getMessage("update"));
    	return "jsonView";
      }

	  @PostMapping(value = "/selectApprovalChk")
	  public String selectApprovalChk(@RequestBody Map<String, String> paramMap, ModelMap model) {
  		  List<Map<String, String>> resultList = wb20Svc.selectApprovalChk(paramMap);
		  model.addAttribute("resultList", resultList);
		  return "jsonView";
	  }


	  @PostMapping(value = "/selectTodoDivList")
	  public String selectTodoDivList(@RequestBody Map<String, String> paramMap, ModelMap model) {
  		  List<Map<String, String>> resultList = wb20Svc.selectTodoDivList(paramMap);
		  model.addAttribute("resultList", resultList);
		  return "jsonView";
	  }

	  @PostMapping(value = "/selectApprovalYnList")
	  public String selectApprovalYnList(@RequestBody Map<String, String> paramMap, ModelMap model) {
  		  List<Map<String, String>> resultList = wb20Svc.selectApprovalYnList(paramMap);
		  model.addAttribute("resultList", resultList);
		  return "jsonView";
	  }

	  @PutMapping(value = "/updateQmMobileApproval")
      public String updateQmMobileApproval(@RequestParam Map<String, String> paramMap, ModelMap model) {
		wb20Svc.updateQmMobileApproval(paramMap);
    	model.addAttribute("resultCode", 200);
    	model.addAttribute("resultMessage", messageUtils.getMessage("update"));
    	return "jsonView";
      }

	  @PostMapping(value = "/selectGetDeptList")
	  public String selectGetDeptList(@RequestBody Map<String, String> paramMap, ModelMap model) {

  		  List<Map<String, String>> resultList = wb20Svc.selectGetDeptList(paramMap);
		  model.addAttribute("resultList", resultList);
		  return "jsonView";

	  }

	  // 공통 결재상태 불러오기 - OLD 사용안함
	  @PostMapping(value = "/selectGetApprovalList")
	  public String selectApprovalGetList(@RequestBody Map<String, String> paramMap, ModelMap model) {

  		  List<Map<String, String>> resultList = wb20Svc.selectGetApprovalList(paramMap);
		  model.addAttribute("resultList", resultList);
		  return "jsonView";

	  }

	  //공통 결재승인(등록)
	  //주의: 클래스 레벨 @Transactional에 이 메서드를 그대로 두면, 서비스(WB20SvcImpl)가 같은 트랜잭션에
	  //참여(join)한 상태에서 검증 예외(RuntimeException)를 던질 때 트랜잭션이 rollback-only로 표시되고,
	  //아래 catch가 예외를 정상적으로 처리해 메서드가 정상 종료되어도 커밋 시점에 UnexpectedRollbackException이
	  //발생해 ExceptionAdvice로 넘어가면서 catch에서 만든 resultMessage(예: 순차결재 검증 메시지)가 무시된다.
	  //이를 막기 위해 이 메서드만 트랜잭션을 열지 않도록 하여 서비스가 트랜잭션을 온전히 소유하게 한다.
	  @Transactional(propagation = Propagation.NOT_SUPPORTED)
	  @PostMapping(value = "/insertApprovalLine")
	  public String insertApprovalLine(@RequestBody Map<String, String> paramMap, ModelMap model) {
	    	try {
	    		Map<String, String> result = wb20Svc.insertApprovalLine(paramMap);
	    	    model.addAttribute("result", result);

		    	model.addAttribute("resultCode", 200);
		    	model.addAttribute("resultMessage", messageUtils.getMessage("update"));
		    	try {
		    		// 결재 처리자 및 신청자/다음결재자의 미결재 건수 갱신
		    		String coCd = paramMap.get("coCd");
		    		String usrId = paramMap.get("usrId");
		    		String reqId = paramMap.get("reqId");
		    		String salesMngId = paramMap.get("salesMngId");

		    		// 다음 차례가 된 결재자(Next Approver)를 실시간 결재선에서 조회하여 툴팁 알림 전달
		    		String nextApprover = null;
		    		List<Map<String, String>> lines = null;
		    		try {
		    			Map<String, String> qMap = new HashMap<>();
		    			String tNo = paramMap.get("todoNo") != null ? paramMap.get("todoNo") : reqId;
		    			qMap.put("todoNo", tNo);
		    			qMap.put("coCd", coCd);
		    			if (paramMap.get("todoDiv2CodeId") != null) {
		    				qMap.put("todoDiv2CodeId", paramMap.get("todoDiv2CodeId"));
		    			}
		    			lines = wb20Svc.selectGetApprovalList(qMap);
		    			if (lines != null) {
		    				// selectGetApprovalList는 SANCTN_SN DESC로 정렬되므로, 결재 순번(오름차순)으로 재정렬
		    				List<Map<String, String>> sortedLines = new ArrayList<>(lines);
		    				sortedLines.sort((a, b) -> {
		    					int snA = 0, snB = 0;
		    					try { snA = Integer.parseInt(String.valueOf(a.get("sanctnSn"))); } catch (Exception e) {}
		    					try { snB = Integer.parseInt(String.valueOf(b.get("sanctnSn"))); } catch (Exception e) {}
		    					return Integer.compare(snA, snB);
		    				});
		    				for (Map<String, String> line : sortedLines) {
		    					if ("N".equals(line.get("sanctnSttus")) && !"공유".equals(line.get("todoDiv1CodeNm"))) {
		    						nextApprover = line.get("todoId");
		    						break;
		    					}
		    				}
		    			}
		    		} catch (Exception ignored) {}

		    		if (nextApprover != null) {
		    			Map<String, Object> notiInfo = new HashMap<>();
		    			String drafterNm = paramMap.get("creatNm");
		    			String drafterId = paramMap.get("creatId");
		    			if ((drafterNm == null || drafterNm.isEmpty()) && (drafterId == null || drafterId.isEmpty())) {
		    				try {
		    					if (lines != null && !lines.isEmpty()) {
		    						for (Map<String, String> l : lines) {
		    							if (l.get("creatNm") != null && !l.get("creatNm").isEmpty()) {
		    								drafterNm = l.get("creatNm");
		    								drafterId = l.get("creatId");
		    								break;
		    							}
		    						}
		    					}
		    				} catch (Exception ignored) {}
		    			}
		    			String senderNm = senderNameResolver.resolveSenderNm(drafterNm != null ? drafterNm : paramMap.get("userNm"), drafterNm, drafterId != null ? drafterId : usrId);
		    			String senderId = drafterId != null ? drafterId : (usrId != null ? usrId : (paramMap.get("userId") != null ? paramMap.get("userId") : paramMap.get("todoId")));
		    			notiInfo.put("senderNm", senderNm);
		    			notiInfo.put("senderId", senderId);
		    			notiInfo.put("todoTitl", paramMap.get("todoTitl"));
		    			notiInfo.put("todoDiv2Nm", paramMap.get("todoDiv2CodeNm"));
		    			notiInfo.put("todoDiv2CodeId", paramMap.get("todoDiv2CodeId"));
		    			notiInfo.put("todoNo", paramMap.get("todoNo") != null ? paramMap.get("todoNo") : reqId);
		    			notiInfo.put("actionType", "NEW_APPROVAL");
		    			sseNotificationService.triggerSequentialApprovalNoti(coCd, nextApprover, notiInfo, usrId, reqId, salesMngId, senderId);
		    		} else {
		    			sseNotificationService.triggerCountUpdate(coCd, usrId, reqId, salesMngId);
		    		}
		    	} catch (Exception ignored) {}
	    	}catch(Exception e) {
		    	 model.addAttribute("resultCode", 500);
		    	 String errMsg = e.getMessage();
		    	 if (errMsg != null && (e instanceof IllegalStateException || e instanceof IllegalArgumentException
		    			 || errMsg.contains("결재") || errMsg.contains("승인"))) {
		    		 model.addAttribute("resultMessage", errMsg);
		    	 } else {
		 		 	 model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
		    	 }
	    	}

	    	return "jsonView";
    }
	  
	  //공통 보완요청 버튼 백(등록)
	  @PostMapping(value = "/insertApprovalMemoComment")
	  public String insertApprovalMemoComment(@RequestBody Map<String, String> paramMap, ModelMap model) {
		  try {
			  Map<String, String> result = wb20Svc.insertApprovalMemoComment(paramMap);
	    	  model.addAttribute("result", result);
	    	  
			  model.addAttribute("resultCode", 200);
			  model.addAttribute("resultMessage", messageUtils.getMessage("update"));
		  }catch(Exception e) {
			  model.addAttribute("resultCode", 500);
			  model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
		  }
		  
		  return "jsonView";
	  }

	  @PostMapping(value = "/rejectApprovalLine")
	  public String rejectApprovalLine(@RequestBody Map<String, String> paramMap, ModelMap model) {
		  Map<String, String> result = wb20Svc.rejectApprovalLine(paramMap);
		  model.addAttribute("result", result);
		  try {
			  String coCd = paramMap.get("coCd");
			  String usrId = paramMap.get("usrId");
			  String reqId = paramMap.get("reqId");
			  sseNotificationService.triggerCountUpdate(coCd, usrId, reqId);
		  } catch (Exception ignored) {}
		  return "jsonView";
	  }

	  // 결재라인 싱글 셀렉트 read
	  @PostMapping(value = "/selectSignResUserlst")
	  public String selectSignResUserlst(@RequestBody Map<String, String> paramMap, ModelMap model) {
	    List<Map<String, String>> result = wb20Svc.selectSignResUserlst(paramMap);
	    model.addAttribute("result", result);
	    return "jsonView";
	  }

	  // 결재라인 default read
	  @PostMapping(value = "/selectSignResUserlstInit")
	  public String selectSignResUserlstInit(@RequestBody Map<String, String> paramMap, ModelMap model) {
	    List<Map<String, String>> result = wb20Svc.selectSignResUserlstInit(paramMap);
	    model.addAttribute("result", result);
	    return "jsonView";
	  }

	  //결재라인 부서명등 select
	  @PostMapping(value = "/selectShareUserInfo")
	  public String selectShareUserInfo(@RequestBody Map<String, String> paramMap, ModelMap model) {
		List<Map<String, String>> resultList = wb20Svc.selectShareUserInfo(paramMap);
	    model.addAttribute("resultList", resultList);
	    return "jsonView";
	  }

	//todo 삭제
	@DeleteMapping(value = "/deleteTodoMaster")
	public String deleteTodoMaster(@RequestBody Map<String, String> param, ModelMap model) {
		try {
			wb20Svc.deleteTodoMaster(param);
			model.addAttribute("resultCode", 200);
			model.addAttribute("resultMessage", messageUtils.getMessage("delete"));
		}catch(Exception e) {
	    	 model.addAttribute("resultCode", 500);
	 		 model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
		}
		return "jsonView";
	}


	@PostMapping(value = "/selectMobileTodoSelect")
	  public String selectMobileTodoSelect(@RequestBody Map<String, String> paramMap, ModelMap model) {
		  Map<String, String> result = wb20Svc.selectMobileTodoSelect(paramMap);
		  model.addAttribute("result", result);
		  return "jsonView";
	  }

	//최종결재 완료여부
	@PostMapping(value = "/selectTodoFinalYn")
	public String selectTodoFinalYn(@RequestBody Map<String, String> paramMap, ModelMap model) {
		Map<String, String> result = wb20Svc.selectTodoFinalYn(paramMap);
	    model.addAttribute("result", result);
	    return "jsonView";
	}


	@PostMapping(value = "/updateApprovalCancle")
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	public String updateApprovalCancle(@RequestBody Map<String, String> paramMap, ModelMap model) {
		try {
			wb20Svc.updateApprovalCancle(paramMap);
			model.addAttribute("resultCode", 200);
	    	model.addAttribute("resultMessage", messageUtils.getMessage("cancel"));
		}catch(Exception e) {
			model.addAttribute("resultCode", 500);
			model.addAttribute("resultMessage", e.getMessage() != null ? e.getMessage() : messageUtils.getMessage("fail"));
		}

		return "jsonView";
    }

    // 화면에 결재자정보 해당유저가 있으면 결재/공유 버튼 활성화 자료 검색
	@PostMapping(value = "/selectCurrentUserApprovalDataList")
		public String selectCurrentUserApprovalDataList(@RequestBody Map<String, String> paramMap, ModelMap model) {
			List<Map<String, String>> resultList = wb20Svc.selectCurrentUserApprovalDataList(paramMap);
			model.addAttribute("resultList", resultList);
		return "jsonView";
	}

    // 화면에 결재자정보 해당유저가 있으면 결재/공유 버튼 활성화에서 결재버튼 클릭시 실행시 해당 자료 검색
    @PostMapping(value = "/selectCurrentUserApprovalDataListFromTodoKey")
    public String selectCurrentUserApprovalDataListFromTodoKey(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> resultList = wb20Svc.selectCurrentUserApprovalDataListFromTodoKey(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }

    // 카카오톡 수신여부 목록 조회
    @PostMapping(value = "/selectKakaoReceiveList")
    public String selectKakaoReceiveList(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> resultList = wb20Svc.selectKakaoReceiveList(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }

    // 카카오톡 수신여부 저장
    @PutMapping(value = "/saveKakaoReceiveList")
    public String saveKakaoReceiveList(@RequestBody Map<String, Object> paramMap, ModelMap model) {
        try {
            int result = wb20Svc.saveKakaoReceiveList(paramMap);
            model.addAttribute("resultCode", 200);
            model.addAttribute("resultMessage", messageUtils.getMessage("save"));
            model.addAttribute("saveCount", result);
        } catch (Exception e) {
            model.addAttribute("resultCode", 500);
            model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
        }
        return "jsonView";
    }

	// PFU 공유자 등록
    @PostMapping(value = "/insertPfuShareUser")
    public String insertPfuShareUser(@RequestBody Map<String, String> paramMap, ModelMap model) throws Exception {
        try {
            if(wb20Svc.insertPfuShareUser(paramMap) !=0 ) {
                model.addAttribute("resultCode", 200);
                model.addAttribute("resultMessage", messageUtils.getMessage("insert"));
            } else {
                model.addAttribute("resultCode", 500);
                model.addAttribute("resultMessage", messageUtils.getMessage("fail"));
            }
        } catch(Exception e) {
            model.addAttribute("resultCode", 900);
            model.addAttribute("resultMessage", e.getMessage());
        }
        return "jsonView";
    }

    // 마인드맵 전용 계층형 TO-DO 조회
    @PostMapping(value = "/selectToDoMindMap")
    public String selectToDoMindMap(@RequestBody Map<String, String> paramMap, ModelMap model) {
        List<Map<String, String>> resultList = wb20Svc.selectToDoMindMap(paramMap);
        model.addAttribute("resultList", resultList);
        return "jsonView";
    }
}
