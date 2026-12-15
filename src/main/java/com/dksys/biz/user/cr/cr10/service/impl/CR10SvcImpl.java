package com.dksys.biz.user.cr.cr10.service.impl;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.admin.cm.cm08.service.CM08Svc;
import com.dksys.biz.admin.cm.cm15.service.CM15Svc;
import com.dksys.biz.user.cr.cr10.mapper.CR10Mapper;
import com.dksys.biz.user.cr.cr10.service.CR10Svc;
import com.dksys.biz.user.qm.qm01.mapper.QM01Mapper;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

@Service
@Transactional(rollbackFor = Exception.class)
public class CR10SvcImpl implements CR10Svc {

  @Autowired
  CR10Mapper cr10Mapper;

  @Autowired
  QM01Mapper QM01Mapper;
  
  @Autowired
  CM15Svc cm15Svc;

  @Autowired
  CM08Svc cm08Svc;

  @Override
  public int selectLgistReqPageCount(Map<String, String> paramMap) {
    return cr10Mapper.selectLgistReqPageCount(paramMap);
  }

  @Override
  public List<Map<String, String>> selectLgistReqPageList(Map<String, String> paramMap) {
    return cr10Mapper.selectLgistReqPageList(paramMap);
  }

  @Override
  public List<Map<String, String>> selectLgistReqList(Map<String, String> paramMap) {
    return cr10Mapper.selectLgistReqList(paramMap);
  }

  @Override
  public List<Map<String, String>> selectSelesCdList(Map<String, String> paramMap) {
    Map<String, Object> queryParam = new HashMap<String, Object>();
    if (paramMap != null) {
      queryParam.putAll(paramMap);
      String extraRaw = paramMap.get("extraSalesCds");
      if (extraRaw != null && !extraRaw.trim().isEmpty()) {
        List<String> extraList = new ArrayList<String>();
        for (String token : extraRaw.split(",")) {
          String s = token.trim();
          if (!s.isEmpty() && !extraList.contains(s)) {
            extraList.add(s);
          }
        }
        if (!extraList.isEmpty()) {
          queryParam.put("extraSalesCdList", extraList);
        }
      }
    }
    return cr10Mapper.selectSelesCdList(queryParam);
  }

  @Override
  public List<Map<String, String>> selectLgistReqMapList(Map<String, String> paramMap) {
    return cr10Mapper.selectLgistReqMapList(paramMap);
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> selectLgistComplBudgetList(Map<String, Object> paramMap) {
    List<String> lgistNoList = new ArrayList<String>();
    if (paramMap != null) {
      Object rawList = paramMap.get("lgistNoList");
      if (rawList instanceof List) {
        for (Object o : (List<?>) rawList) {
          String s = o == null ? "" : String.valueOf(o).trim();
          if (!s.isEmpty() && !lgistNoList.contains(s)) {
            lgistNoList.add(s);
          }
        }
      } else if (paramMap.get("lgistNo") != null) {
        for (String token : String.valueOf(paramMap.get("lgistNo")).split(",")) {
          String s = token.trim();
          if (!s.isEmpty() && !lgistNoList.contains(s)) {
            lgistNoList.add(s);
          }
        }
      }
    }
    if (lgistNoList.isEmpty()) {
      return new ArrayList<Map<String, Object>>();
    }
    Map<String, Object> queryParam = new HashMap<String, Object>();
    queryParam.put("lgistNoList", lgistNoList);
    return cr10Mapper.selectLgistComplBudgetList(queryParam);
  }

  @Override
  public List<Map<String, String>> selectSelesCdViewList(Map<String, String> paramMap) {
    return cr10Mapper.selectSelesCdViewList(paramMap);
  }

  @Override
  public Map<String, String> selectLgistMastInfo(Map<String, String> paramMap) {
    return cr10Mapper.selectLgistMastInfo(paramMap);
  }
  @Override
  public Map<String, String> selectDefaultLgistLocation(Map<String, String> paramMap) {
    return cr10Mapper.selectDefaultLgistLocation(paramMap);
  }

  @Override
  public Map<String, String> selectDefaultTrnsDiv(Map<String, String> paramMap) {
    return cr10Mapper.selectDefaultTrnsDiv(paramMap);
  }
  
  @Override
  public List<Map<String, String>> selectLgistHistoryList(Map<String, String> paramMap) {
    return cr10Mapper.selectLgistHistoryList(paramMap);
  }
  
  @Override
  public List<Map<String, String>> selectLgistItemList(Map<String, String> paramMap) {
	  List<Map<String, String>> list = cr10Mapper.selectLgistItemList(paramMap);

	  String lgistNo = paramMap.get("lgistNo");
	  for (Map<String, String> row : list) {
	      String seq = row.get("lgistNoSeq");
	      String hasImg = row.get("hasImg");
	      if ("Y".equalsIgnoreCase(hasImg)) {
	          row.put("imgUrl", "/user/cr/cr10/itemListImage?lgistNo=" + lgistNo + "&lgistNoSeq=" + seq);
	      } else {
	          row.put("imgUrl", "");
	      }
	  }
	  return list;
  }

  @Override
  public List<Map<String, String>> selectLgistItemPartList(Map<String, String> paramMap) {
      List<Map<String, String>> list = cr10Mapper.selectLgistItemPartList(paramMap);

      String lgistNo = paramMap.get("lgistNo");
      for (Map<String, String> row : list) {
          String lgistNoSeq = row.get("lgistNoSeq");
          String itemPartNoSeq = row.get("lgistItemPartNoSeq");
          String hasImg = row.get("hasImg");
          if ("Y".equalsIgnoreCase(hasImg)) {
              row.put("imgUrl", "/user/cr/cr10/itemPartListImage?lgistNo=" + lgistNo
                      + "&lgistNoSeq=" + lgistNoSeq + "&lgistItemPartNoSeq=" + itemPartNoSeq + "&imgNo=1");
          } else {
              row.put("imgUrl", "");
          }
          String hasImg2 = row.get("hasImg2");
          if ("Y".equalsIgnoreCase(hasImg2)) {
              row.put("imgUrl2", "/user/cr/cr10/itemPartListImage?lgistNo=" + lgistNo
                      + "&lgistNoSeq=" + lgistNoSeq + "&lgistItemPartNoSeq=" + itemPartNoSeq + "&imgNo=2");
          } else {
              row.put("imgUrl2", "");
          }
      }
      return list;
  }


  @Override
  public Map<String, Object> checkLgistItemImage(Map<String, String> paramMap) {
  	  return cr10Mapper.checkLgistItemImage(paramMap);
  }
	
  @Override
  public String selectLgistAppCount(Map<String, String> paramMap) {
	  return cr10Mapper.selectLgistAppCount(paramMap);
  }

  @Override
  public List<Map<String, String>> selectLgistAppList(Map<String, String> paramMap) {
    return cr10Mapper.selectLgistAppList(paramMap);
  }

  @Override
  public Map<String, String> insertLgistMast(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {

	  	Map rtnMap = new HashMap();
	  	
	    Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
	    Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

		//---------------------------------------------------------------
		//첨부 화일 처리 권한체크 시작 -->파일 업로드, 삭제 권한 없으면 Exception 처리 됨
	  	//   필수값 :  jobType, userId, comonCd
		//---------------------------------------------------------------
		List<Map<String, String>> uploadFileList = gsonDtl.fromJson(paramMap.get("uploadFileArr"), dtlMap);
		if (uploadFileList.size() > 0) {
				//접근 권한 없으면 Exception 발생
				paramMap.put("jobType", "fileUp");
				cm15Svc.selectFileAuthCheck(paramMap);
		}
		//---------------------------------------------------------------
		//첨부 화일 권한체크  끝
		//---------------------------------------------------------------
		List<Map<String, Object>> validatedReqList = parseAndValidateReqList(paramMap, gsonDtl, dtlMap);
		paramMap.put("reqNo", validatedReqList.isEmpty() ? "" : String.valueOf(validatedReqList.get(0).get("reqNo")));

		String  lgistNo = String.valueOf(cr10Mapper.selectLgistNoNext(paramMap));
		paramMap.put("lgistNo", lgistNo);
		int result = cr10Mapper.insertLgistMast(paramMap);
		rtnMap.put("result", String.valueOf(result));
		rtnMap.put("lgistNo", lgistNo);

		saveLgistReqMappings(lgistNo, validatedReqList, paramMap);

	    List<Map<String, String>> salesCdList = gsonDtl.fromJson(paramMap.get("salesCdArr"), dtlMap);
	    for (Map<String, String> dtl : salesCdList) {
	    	dtl.put("lgistNo", lgistNo);
	    	dtl.put("userId", paramMap.get("userId"));
	    	dtl.put("pgmId", paramMap.get("pgmId"));
	    	

			paramMap.put("salesCd", dtl.get("salesCd"));
			
	    	String dtaChk = dtl.get("dtaChk").toString();
	    	if ("I".equals(dtaChk)) {
	    		cr10Mapper.insertLgistDetail(dtl);
	    	} else if ("U".equals(dtaChk)) {
	    		cr10Mapper.updateLgistDetail(dtl);
	    	} else if ("D".equals(dtaChk)) {
	    		cr10Mapper.deleteLgistDetail(dtl);
	    	}
	    }

		if (paramMap.get("tripRptS") != null && paramMap.get("tripRptS").length() > 0 && !"\"\"".equals(paramMap.get("tripRptS"))) {
			List<Map<String, String>> tripRptS = gsonDtl.fromJson(paramMap.get("tripRptS"), dtlMap);
			List<MultipartFile> files = mRequest.getFiles("lgistFiles");
			String[] seqArr = mRequest.getParameterValues("lgistFilesSeq");
			Map<String, MultipartFile> fileMap = new HashMap<>();
			if (files != null && seqArr != null) {
				int n = Math.min(files.size(), seqArr.length);
				for (int i = 0; i < n; i++) {
					String seq = (seqArr[i] == null) ? "" : seqArr[i].trim();
					MultipartFile mf = files.get(i);
					if (seq.isEmpty() || mf == null || mf.isEmpty()) continue;
					fileMap.put(seq, mf);
				}
			}

			for (Map<String, String> dtl : tripRptS) {
				dtl.put("lgistNo", lgistNo);
				dtl.put("userId", paramMap.get("userId"));
				dtl.put("pgmId", paramMap.get("pgmId"));

				String seq = dtl.get("lgistNoSeq");
				if (seq == null || seq.trim().isEmpty()) {
					seq = dtl.get("workRptNoSeq");
				}
				MultipartFile mf = (seq == null) ? null : fileMap.get(seq);

				if (mf != null && !mf.isEmpty()) {
					byte[] blob = mf.getBytes();
					String orgName = safeFileName(mf.getOriginalFilename(), 50);
					String mime = (mf.getContentType() == null) ? "" : mf.getContentType();
					dtl.put("lgistItemImgNm", orgName);
					dtl.put("lgistItemImgMime", mime);
					@SuppressWarnings("unchecked")
					Map raw = (Map) dtl;
					raw.put("lgistItemImg", blob);
				} else {
					dtl.put("lgistItemImgNm", "");
					dtl.put("lgistItemImgMime", "");
					@SuppressWarnings("unchecked")
					Map raw = (Map) dtl;
					raw.put("lgistItemImg", null);
				}

				String updCheck = dtl.get("updCheck");
				if ("D".equals(updCheck)) {
					cr10Mapper.deleteLgistItemImageDetail(dtl);
				} else {
					cr10Mapper.mergeLgistItemImageDetail(dtl);
				}
			}
		}

		if (paramMap.get("partListS") != null && paramMap.get("partListS").length() > 0 && !"\"\"".equals(paramMap.get("partListS"))) {
			List<Map<String, String>> partListS = gsonDtl.fromJson(paramMap.get("partListS"), dtlMap);
			List<MultipartFile> filesp = mRequest.getFiles("partFiles");
			String[] seqArrp = mRequest.getParameterValues("partFilesSeq");
			Map<String, MultipartFile> fileMapp = new HashMap<>();
			if (filesp != null && seqArrp != null) {
				int n = Math.min(filesp.size(), seqArrp.length);
				for (int i = 0; i < n; i++) {
					String seq = (seqArrp[i] == null) ? "" : seqArrp[i].trim();
					MultipartFile mf = filesp.get(i);
					if (seq.isEmpty() || mf == null || mf.isEmpty()) continue;
					fileMapp.put(seq, mf);
				}
			}

			for (Map<String, String> dtl : partListS) {
				dtl.put("lgistNo", lgistNo);
				dtl.put("userId", paramMap.get("userId"));
				dtl.put("pgmId", paramMap.get("pgmId"));

				String seq = dtl.get("lgistPartNoSeq");
				if (seq == null || seq.trim().isEmpty()) {
					seq = dtl.get("workRptNoSeq");
				}
				MultipartFile mf = (seq == null) ? null : fileMapp.get(seq);

				if (mf != null && !mf.isEmpty()) {
					byte[] blob = mf.getBytes();
					String orgName = safeFileName(mf.getOriginalFilename(), 50);
					String mime = (mf.getContentType() == null) ? "" : mf.getContentType();
					dtl.put("lgistPartImgNm", orgName);
					dtl.put("lgistPartImgMime", mime);
					@SuppressWarnings("unchecked")
					Map raw = (Map) dtl;
					raw.put("lgistPartImg", blob);
				} else {
					dtl.put("lgistPartImgNm", "");
					dtl.put("lgistPartImgMime", "");
					@SuppressWarnings("unchecked")
					Map raw = (Map) dtl;
					raw.put("lgistPartImg", null);
				}

				String updCheck = dtl.get("updCheck");
				if ("D".equals(updCheck)) {
					cr10Mapper.deleteLgistPartImageDetail(dtl);
				} else {
					cr10Mapper.mergeLgistPartImageDetail(dtl);
				}
			}
		}

		//---------------------------------------------------------------
		//첨부 화일 처리 시작  (처음 등록시에는 화일 삭제할게 없음)
		//---------------------------------------------------------------
		processItemPartS(paramMap, mRequest, gsonDtl, dtlMap, lgistNo);

		if (uploadFileList.size() > 0) {
		    paramMap.put("fileTrgtTyp", paramMap.get("pgmId"));
//		    paramMap.put("fileTrgtKey", lgistNo);
		    cm08Svc.uploadFile(paramMap, mRequest);
		}
		//---------------------------------------------------------------
		//첨부 화일 처리  끝
		//---------------------------------------------------------------

		//---------------------------------------------------------------
		//결재 처리 시작
		//---------------------------------------------------------------
//	    List<Map<String, String>> reqList = cr10Mapper.selectTodoAppReqList(paramMap);
//	    List<Map<String, String>> toDoAppList = gsonDtl.fromJson(reqList.toString(), dtlMap);
//	    /*
//	    DecimalFormat df = new DecimalFormat("00000");
//	    int numKey = Integer.valueOf(paramMap.get("fileTrgtKey"));
//	    */
//	    String todoDiv2CodeId = paramMap.get("lgistNo");
//	    int sanctnSn = cr10Mapper.selectTodoAppSanctnSn(paramMap);
//	    for (Map<String, String> dtl : toDoAppList) {
//	    	dtl.put("sanctnSn", String.valueOf(sanctnSn));
//	    	dtl.put("userId", paramMap.get("userId"));
//	    	dtl.put("pgmId", paramMap.get("pgmId"));
//	    	dtl.put("pgPath", paramMap.get("pgPath"));
//	    	dtl.put("pgParam", paramMap.get("pgParam"));
//	    	dtl.put("todoDiv2CodeId", todoDiv2CodeId);
//	    	cr10Mapper.insertTodoAppList(dtl);
//	    	sanctnSn++;
//	    }
//
//	    paramMap.put("todoDiv1CodeId", paramMap.get("appDiv"));
//	    paramMap.put("todoDiv2CodeId", todoDiv2CodeId);
//	    cr10Mapper.updateLgistMastTodoApp(paramMap);
		//---------------------------------------------------------------
		//결재 처리  끝
		//---------------------------------------------------------------

		//신 결재 처리
		Gson gson = new Gson();		
		String pgParam = "{\"fileTrgtKey\":\"" + String.valueOf(paramMap.get("fileTrgtKey")) + "\""
			+ ",\"coCd\":\"" + String.valueOf(paramMap.get("coCd")) + "\""
			+ ",\"ordrsNo\":\"" + String.valueOf(paramMap.get("ordrsNo")) + "\""
			+ ",\"lgistNo\":\"" + String.valueOf(paramMap.get("lgistNo")) + "\""
			+ ",\"actionType\":\"U\"}";
		String todoTitle1 = lgistNo + " 물류진행요청 공유"; 
		
		Type stringList2 = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowSharngListArr"), stringList2);
		if (sharngArr != null && sharngArr.size() > 0 ) {
			int i = 0;
	        for (Map<String, String> sharngMap : sharngArr) {
	            try {	 
	            	    sharngMap.put("reqNo", paramMap.get("lgistNo"));
	            	    sharngMap.put("fileTrgtKey", String.valueOf(paramMap.get("fileTrgtKey")));
	            	    sharngMap.put("pgmId", paramMap.get("pgmId"));
	            	    sharngMap.put("userId", paramMap.get("userId"));
	            	    sharngMap.put("sanCtnSn",Integer.toString(i+1));
	            	    sharngMap.put("pgParam", pgParam);
	            	    sharngMap.put("todoTitle", todoTitle1);
	                	QM01Mapper.insertWbsSharngList(sharngMap);       		
	            	i++;
	            } catch (Exception e) {
	                System.out.println("error2"+e.getMessage());
	            }
	        }
		}

		
		String todoTitle2 = lgistNo + " 물류진행요청 결재"; 
		
		//결재
		Type stringList3 = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		List<Map<String, String>> approvalArr = gson.fromJson(paramMap.get("rowApprovalListArr"), stringList3);
		if (approvalArr != null && approvalArr.size() > 0 ) {
			int i = 0;
	        for (Map<String, String> approvalMap : approvalArr) {
	            try {	 
		            	approvalMap.put("reqNo", paramMap.get("lgistNo"));
		            	approvalMap.put("fileTrgtKey",String.valueOf(paramMap.get("fileTrgtKey")));
		            	approvalMap.put("pgmId", paramMap.get("pgmId"));
		            	approvalMap.put("userId", paramMap.get("userId"));
		            	approvalMap.put("sanCtnSn",Integer.toString(i+1));
		            	approvalMap.put("pgParam", pgParam);
		            	approvalMap.put("todoTitle", todoTitle2);
	                	QM01Mapper.insertWbsApprovalList(approvalMap);       		
	                	i++;
	            } catch (Exception e) {
	                System.out.println("error2"+e.getMessage());
	            }
	        }
		}
		//신 결재 끝
	    return rtnMap;
  }
  
  private void assertApprovalEditable(Map<String, String> paramMap) throws Exception {
    int lockCnt = cr10Mapper.selectApprovalLockCntByFileTrgtKey(paramMap);
    if (lockCnt > 0) {
      throw new Exception("결재진행된 정보는 수정이불가능 합니다.");
    }
  }

  private void assertLgistNotCostClosed(Map<String, String> paramMap) {
    if (paramMap == null) {
      return;
    }
    String fileTrgtKey = paramMap.get("fileTrgtKey") == null ? "" : paramMap.get("fileTrgtKey").trim();
    String lgistNo = paramMap.get("lgistNo") == null ? "" : paramMap.get("lgistNo").trim();
    if (fileTrgtKey.isEmpty() && lgistNo.isEmpty()) {
      return;
    }
    Map<String, String> qParam = new HashMap<String, String>();
    qParam.put("fileTrgtKey", fileTrgtKey);
    qParam.put("lgistNo", lgistNo);
    Map<String, Object> lockRow = cr10Mapper.selectLgistLockStatus(qParam);
    if (lockRow != null) {
      String closeYn = lockRow.get("costCloseYn") == null ? "N" : String.valueOf(lockRow.get("costCloseYn")).trim().toUpperCase();
      if ("Y".equals(closeYn)) {
        String dispNo = lockRow.get("lgistNo") == null ? lgistNo : String.valueOf(lockRow.get("lgistNo"));
        throw new IllegalStateException("비용마감 처리된 물류요청서(" + dispNo + ")는 수정/삭제할 수 없습니다. 비용마감취소 후 처리해 주세요.");
      }
    }
  }

  private void assertSpecrts03User(String userId, String actionLabel) {
    String uid = userId == null ? "" : userId.trim();
    String allowedRaw = cr10Mapper.selectSpecrts03UserIds();
    Set<String> allowedUsers = new HashSet<String>();
    if (allowedRaw != null) {
      for (String token : allowedRaw.replace(" ", "").split(",")) {
        if (!token.trim().isEmpty()) {
          allowedUsers.add(token.trim());
        }
      }
    }
    if (uid.isEmpty() || (!allowedUsers.isEmpty() && !allowedUsers.contains(uid))) {
      throw new IllegalStateException("물류담당자만 " + actionLabel + " 할 수 있습니다.");
    }
  }
  
  @Override
  public int updateLgistMast(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
	assertApprovalEditable(paramMap);
	assertLgistNotCostClosed(paramMap);
//	Gson gson = new Gson();
	Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
	Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>(){}.getType();

	//---------------------------------------------------------------
	//첨부 화일 처리 권한체크 시작 -->파일 업로드, 삭제 권한 없으면 Exception 처리 됨
  	//   필수값 :  jobType, userId, comonCd
	//---------------------------------------------------------------
    HashMap<String, String> param = new HashMap<>();
    param.put("userId", paramMap.get("userId"));
	param.put("coCd", paramMap.get("coCd"));
    param.put("comonCd", paramMap.get("comonCd"));  //프로트엔드에 넘어온 화일 저장 위치 정보

	List<Map<String, String>> uploadFileList = gsonDtl.fromJson(paramMap.get("uploadFileArr"), dtlMap);
	if (uploadFileList.size() > 0) {
			//접근 권한 없으면 Exception 발생 (jobType, userId, comonCd 3개 필수값 필요)
			param.put("jobType", "fileUp");
			cm15Svc.selectFileAuthCheck(param);
	}
	String[] deleteFileArr = gsonDtl.fromJson(paramMap.get("deleteFileArr"), String[].class);
	List<String> deleteFileList = Arrays.asList(deleteFileArr);
    for(String fileKey : deleteFileList) {  // 삭제할 파일 하나씩 점검 필요(전체 목록에서 삭제 선택시 필요함)
		    Map<String, String> fileInfo = cm08Svc.selectFileInfo(fileKey);
			//접근 권한 없으면 Exception 발생
		    param.put("comonCd", fileInfo.get("comonCd"));  //삭제할 파일이 보관된 저장 위치 정보
		    param.put("jobType", "fileDelete");
			cm15Svc.selectFileAuthCheck(param);
	}
	//---------------------------------------------------------------
	//첨부 화일 권한체크  끝
	//---------------------------------------------------------------

	List<Map<String, Object>> validatedReqList = parseAndValidateReqList(paramMap, gsonDtl, dtlMap);
	paramMap.put("reqNo", validatedReqList.isEmpty() ? "" : String.valueOf(validatedReqList.get(0).get("reqNo")));

	int result = cr10Mapper.deleteLgistDetailAll(paramMap);
		result = cr10Mapper.updateLgistMast(paramMap);
	saveLgistReqMappings(paramMap.get("lgistNo"), validatedReqList, paramMap);


    List<Map<String, String>> salesCdList = gsonDtl.fromJson(paramMap.get("salesCdArr"), dtlMap);
    for (Map<String, String> dtl : salesCdList) {
    	dtl.put("userId", paramMap.get("userId"));
    	dtl.put("pgmId", paramMap.get("pgmId"));
    	

		paramMap.put("salesCd", dtl.get("salesCd"));
		
    	//      반복문에서는 각 맵(dtl)에 "userId"와 "pgmId"를 추가
    	String dtaChk = dtl.get("dtaChk").toString();
    	/* "dtaChk" 값을 확인하여
    	 * "I"인 경우 cr10Mapper.insertLgistDetail(dtl)을 호출하여 프로젝트 세부정보를 삽입하고,
    	 * "U"인 경우 cr10Mapper.updateLgistDetail(dtl)을 호출하여 프로젝트 세부정보를 업데이트하고,
    	 * "D"인 경우 * cr10Mapper.deleteLgistDetail(dtl)을 호출하여 프로젝트 세부정보를 삭제.		 */
    	if ("I".equals(dtaChk)) {
    		//dtl.put("prjctSeq", paramMap.get("prjctSeq"));
    		cr10Mapper.insertLgistDetail(dtl);
    	} else if ("U".equals(dtaChk)) {
    		cr10Mapper.updateLgistDetail(dtl);
    	} else if ("D".equals(dtaChk)) {
    		cr10Mapper.deleteLgistDetail(dtl);
    	}
    }


    List<Map<String, String>> tripRptS = gsonDtl.fromJson(paramMap.get("tripRptS"), dtlMap);

	// 1) 업로드 파일/seq 수신
	List<MultipartFile> files = mRequest.getFiles("lgistFiles");
	String[] seqArr = mRequest.getParameterValues("lgistFilesSeq");

	// 2) seq -> MultipartFile 매핑(Map)
	Map<String, MultipartFile> fileMap = new HashMap<>();
	if (files != null && seqArr != null) {
	    int n = Math.min(files.size(), seqArr.length);
	    for (int i = 0; i < n; i++) {
	        String seq = (seqArr[i] == null) ? "" : seqArr[i].trim();
	        MultipartFile mf = files.get(i);
	        if (seq.isEmpty() || mf == null || mf.isEmpty()) continue;
	        fileMap.put(seq, mf); // key = LGIST_NO_SEQ
	    }
	}
	
    for (Map<String, String> dtl : tripRptS) {
    	dtl.put("userId", paramMap.get("userId"));
    	dtl.put("pgmId", paramMap.get("pgmId"));


        // dtl에서 매핑키(seq) 추출: 프론트에서 넣은 키명에 맞추세요
        // 보통 lgistNoSeq 또는 workRptNoSeq 중 하나로 들어옵니다.
        String seq = dtl.get("lgistNoSeq");
        if (seq == null || (seq == null || seq.trim().isEmpty())) {
            seq = dtl.get("workRptNoSeq"); // fallback
        }

        MultipartFile mf = (seq == null) ? null : fileMap.get(seq);

        if (mf != null && !mf.isEmpty()) {
            // BLOB 저장용 byte[]
            byte[] blob = mf.getBytes();

            // 파일명(컬럼 50자 제한 고려)
            String orgName = safeFileName(mf.getOriginalFilename(), 50);
            String mime = (mf.getContentType() == null) ? "" : mf.getContentType();

            // MyBatis 파라미터로 넘길 값 세팅
            // mapper XML에서 #{lgistItemImg, jdbcType=BLOB} 로 받도록
            dtl.put("lgistItemImgNm", orgName);
            dtl.put("lgistItemImgMime", mime);

            // Map<String,String>에는 byte[]를 put할 수 없습니다.
            // 해결: (A) Map<String,Object>로 바꾸거나, (B) 별도 파라미터 객체를 써야 합니다.
            // 아래는 최소 수정으로 가능한 방식: Map을 Object로 캐스팅해서 byte[]를 넣는 우회
            @SuppressWarnings("unchecked")
            Map raw = (Map) dtl;
            raw.put("lgistItemImg", blob);
        } else {
            // 파일이 없으면 이미지 컬럼은 넣지 않거나 null 처리
            // update일 경우 기존 BLOB 유지하려면 XML에서 <if test="lgistItemImg != null"> 처리 필요
            dtl.put("lgistItemImgNm", "");
            dtl.put("lgistItemImgMime", "");
            @SuppressWarnings("unchecked")
            Map raw = (Map) dtl;
            raw.put("lgistItemImg", null);
        }

    	String updCheck = dtl.get("updCheck").toString();
    	/* "updCheck" 값을 확인하여 */
    	if ("D".equals(updCheck)) {
    		cr10Mapper.deleteLgistItemImageDetail(dtl);
    	} else {
    		cr10Mapper.mergeLgistItemImageDetail(dtl);
    	}
    }
    
    List<Map<String, String>> partListS = null;
    if(paramMap.get("partListS") != null && paramMap.get("partListS").length() > 0 && !"\"\"".equals(paramMap.get("partListS")) ) {
	    partListS = gsonDtl.fromJson(paramMap.get("partListS"), dtlMap);
		List<MultipartFile> filesp = mRequest.getFiles("partFiles");
		String[] seqArrp = mRequest.getParameterValues("partFilesSeq");
		Map<String, MultipartFile> fileMapp = new HashMap<>();
		if (filesp != null && seqArrp != null) {
		    int n = Math.min(filesp.size(), seqArrp.length);
		    for (int i = 0; i < n; i++) {
		        String seq = (seqArrp[i] == null) ? "" : seqArrp[i].trim();
		        MultipartFile mf = filesp.get(i);
		        if (seq.isEmpty() || mf == null || mf.isEmpty()) continue;
		        fileMapp.put(seq, mf); 
		    }
		}
		for (Map<String, String> dtl : partListS) {
	    	dtl.put("userId", paramMap.get("userId"));
	    	dtl.put("pgmId", paramMap.get("pgmId"));
	        String seq = dtl.get("lgistPartNoSeq");
	        if (seq == null || (seq == null || seq.trim().isEmpty())) {
	            seq = dtl.get("workRptNoSeq"); 
	        }
	        MultipartFile mf = (seq == null) ? null : fileMapp.get(seq);
	        if (mf != null && !mf.isEmpty()) {
	            byte[] blob = mf.getBytes();
	            String orgName = safeFileName(mf.getOriginalFilename(), 50);
	            String mime = (mf.getContentType() == null) ? "" : mf.getContentType();
	            dtl.put("lgistPartImgNm", orgName);
	            dtl.put("lgistPartImgMime", mime);
	            @SuppressWarnings("unchecked")
	            Map raw = (Map) dtl;
	            raw.put("lgistPartImg", blob);
	        } else {
	            dtl.put("lgistPartImgNm", "");
	            dtl.put("lgistPartImgMime", "");
	            @SuppressWarnings("unchecked")
	            Map raw = (Map) dtl;
	            raw.put("lgistPartImg", null);
	        }
	    	String updCheck = dtl.get("updCheck").toString();
	    	if ("D".equals(updCheck)) {
	    		cr10Mapper.deleteLgistPartImageDetail(dtl);
	    	} else {
	    		cr10Mapper.mergeLgistPartImageDetail(dtl);
	    	}
	    }
    }

    
    
	//---------------------------------------------------------------
	//첨부 화일 처리 시작
	//---------------------------------------------------------------
    processItemPartS(paramMap, mRequest, gsonDtl, dtlMap, null);

    if (uploadFileList.size() > 0) {
	    paramMap.put("fileTrgtTyp", paramMap.get("pgmId"));
//	    paramMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
	    cm08Svc.uploadFile(paramMap, mRequest);
    }

    for(String fileKey : deleteFileList) {
    	cm08Svc.deleteFile(fileKey);
    }
	//---------------------------------------------------------------
	//첨부 화일 처리  끝
	//---------------------------------------------------------------
    //---------------------------------------------------------------
    //결재 처리 시작 -수정시에도 처리 한 내역이 없다면 결재 처리한다.
    //---------------------------------------------------------------
//    int todoAppCount = cr10Mapper.selectTodoAppCount(paramMap);
//    if(todoAppCount == 0) {
//	    List<Map<String, String>> reqList = cr10Mapper.selectTodoAppReqList(paramMap);
//	    List<Map<String, String>> toDoAppList = gsonDtl.fromJson(reqList.toString(), dtlMap);
//	    String todoDiv2CodeId = paramMap.get("lgistNo");
//	    int sanctnSn = cr10Mapper.selectTodoAppSanctnSn(paramMap);
//	    for (Map<String, String> dtl : toDoAppList) {
//	    	dtl.put("sanctnSn", String.valueOf(sanctnSn));
//	    	dtl.put("userId", paramMap.get("userId"));
//	    	dtl.put("pgmId", paramMap.get("pgmId"));
//	    	dtl.put("pgPath", paramMap.get("pgPath"));
//	    	dtl.put("pgParam", paramMap.get("pgParam"));
//	    	dtl.put("todoDiv2CodeId", todoDiv2CodeId);
//	    	cr10Mapper.insertTodoAppList(dtl);
//	    	sanctnSn++;
//	    }
//
//	    paramMap.put("todoDiv1CodeId", paramMap.get("appDiv"));
//	    paramMap.put("todoDiv2CodeId", todoDiv2CodeId);
//	    cr10Mapper.updateLgistMastTodoApp(paramMap);
//    }
    //---------------------------------------------------------------
    //결재 처리  끝
    //---------------------------------------------------------------

	//신 결재 처리
    
    //일단 기존 리스트 삭제
	QM01Mapper.deleteApprovalList(paramMap); 
	
	Gson gson = new Gson();		
	String pgParam = "{\"fileTrgtKey\":\"" + String.valueOf(paramMap.get("fileTrgtKey")) + "\""
		+ ",\"coCd\":\"" + String.valueOf(paramMap.get("coCd")) + "\""
		+ ",\"ordrsNo\":\"" + String.valueOf(paramMap.get("ordrsNo")) + "\""
		+ ",\"lgistNo\":\"" + String.valueOf(paramMap.get("lgistNo")) + "\""
		+ ",\"actionType\":\"U\"}";
	String todoTitle1 = paramMap.get("lgistNo") + " 물류진행요청 공유"; 
	
	Type stringList2 = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
	List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowSharngListArr"), stringList2);
	if (sharngArr != null && sharngArr.size() > 0 ) {
		int i = 0;
        for (Map<String, String> sharngMap : sharngArr) {
            try {	 
            	    sharngMap.put("reqNo", paramMap.get("lgistNo"));
            	    sharngMap.put("fileTrgtKey", String.valueOf(paramMap.get("fileTrgtKey")));
            	    sharngMap.put("pgmId", paramMap.get("pgmId"));
            	    sharngMap.put("userId", paramMap.get("userId"));
            	    sharngMap.put("sanCtnSn",Integer.toString(i+1));
            	    sharngMap.put("pgParam", pgParam);
            	    sharngMap.put("todoTitle", todoTitle1);
                	QM01Mapper.insertWbsSharngList(sharngMap);       		
            	i++;
            } catch (Exception e) {
                System.out.println("error2"+e.getMessage());
            }
        }
	}

	
	String todoTitle2 = paramMap.get("lgistNo") + " 물류진행요청 결재"; 
	
	//결재
	Type stringList3 = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
	List<Map<String, String>> approvalArr = gson.fromJson(paramMap.get("rowApprovalListArr"), stringList3);
	if (approvalArr != null && approvalArr.size() > 0 ) {
		int i = 0;
        for (Map<String, String> approvalMap : approvalArr) {
            try {	 
	            	approvalMap.put("reqNo", paramMap.get("lgistNo"));
	            	approvalMap.put("fileTrgtKey", String.valueOf(paramMap.get("fileTrgtKey")));
	            	approvalMap.put("pgmId", paramMap.get("pgmId"));
	            	approvalMap.put("userId", paramMap.get("userId"));
	            	approvalMap.put("sanCtnSn",Integer.toString(i+1));
	            	approvalMap.put("pgParam", pgParam);
	            	approvalMap.put("todoTitle", todoTitle2);
                	QM01Mapper.insertWbsApprovalList(approvalMap);       		
                	i++;
            } catch (Exception e) {
                System.out.println("error2"+e.getMessage());
            }
        }
	}
	//신 결재 끝
	
    return result;
  }
  
  private static String safeFileName(String name, int maxLen) {
	    if (name == null) return "";
	    name = name.replace("\\", "/");
	    if (name.contains("/")) name = name.substring(name.lastIndexOf('/') + 1);
	    return (name.length() > maxLen) ? name.substring(name.length() - maxLen) : name;
	}

  /**
   * 설비별 PART LIST(BOM, TB_CR11D13) 저장 공통 처리.
   * insertLgistMast / updateLgistMast / updateLgistlistImage 에서 공통으로 호출한다.
   * lgistNoOverride가 null이 아니면(신규 등록 시 방금 채번된 lgistNo) 그 값으로 lgistNo를 덮어쓴다.
   */
  private int processItemPartS(Map<String, String> paramMap, MultipartHttpServletRequest mRequest,
          Gson gsonDtl, Type dtlMap, String lgistNoOverride) throws IOException {

      String raw = paramMap.get("itemPartS");
      if (raw == null || raw.length() == 0 || "\"\"".equals(raw)) {
          return 0;
      }
      List<Map<String, String>> itemPartS = gsonDtl.fromJson(raw, dtlMap);
      if (itemPartS == null || itemPartS.isEmpty()) {
          return 0;
      }

      List<MultipartFile> files = mRequest.getFiles("itemPartFiles");
      String[] seqArr = mRequest.getParameterValues("itemPartFilesSeq");
      Map<String, MultipartFile> fileMap = new HashMap<>();
      if (files != null && seqArr != null) {
          int n = Math.min(files.size(), seqArr.length);
          for (int i = 0; i < n; i++) {
              String seq = (seqArr[i] == null) ? "" : seqArr[i].trim();
              MultipartFile mf = files.get(i);
              if (seq.isEmpty() || mf == null || mf.isEmpty()) continue;
              fileMap.put(seq, mf);
          }
      }

      List<MultipartFile> files2 = mRequest.getFiles("itemPartFiles2");
      String[] seqArr2 = mRequest.getParameterValues("itemPartFiles2Seq");
      Map<String, MultipartFile> fileMap2 = new HashMap<>();
      if (files2 != null && seqArr2 != null) {
          int n = Math.min(files2.size(), seqArr2.length);
          for (int i = 0; i < n; i++) {
              String seq = (seqArr2[i] == null) ? "" : seqArr2[i].trim();
              MultipartFile mf = files2.get(i);
              if (seq.isEmpty() || mf == null || mf.isEmpty()) continue;
              fileMap2.put(seq, mf);
          }
      }

      int result = 0;
      for (Map<String, String> dtl : itemPartS) {
          if (lgistNoOverride != null) {
              dtl.put("lgistNo", lgistNoOverride);
          }
          dtl.put("userId", paramMap.get("userId"));
          dtl.put("pgmId", paramMap.get("pgmId"));

          String seq = dtl.get("lgistItemPartNoSeq");
          if (seq == null || seq.trim().isEmpty()) {
              seq = dtl.get("workRptNoSeq");
          }
          MultipartFile mf = (seq == null) ? null : fileMap.get(seq);

          if (mf != null && !mf.isEmpty()) {
              byte[] blob = mf.getBytes();
              String orgName = safeFileName(mf.getOriginalFilename(), 50);
              String mime = (mf.getContentType() == null) ? "" : mf.getContentType();
              dtl.put("lgistItemPartImgNm", orgName);
              dtl.put("lgistItemPartImgMime", mime);
              @SuppressWarnings("unchecked")
              Map rawMap = (Map) dtl;
              rawMap.put("lgistItemPartImg", blob);
              dtl.put("lgistItemPartImgSetYn", "Y");
          } else {
              dtl.put("lgistItemPartImgNm", "");
              dtl.put("lgistItemPartImgMime", "");
              @SuppressWarnings("unchecked")
              Map rawMap = (Map) dtl;
              rawMap.put("lgistItemPartImg", null);
              dtl.put("lgistItemPartImgSetYn", "Y".equalsIgnoreCase(dtl.get("imgDelYn")) ? "Y" : "N");
          }

          MultipartFile mf2 = (seq == null) ? null : fileMap2.get(seq);
          if (mf2 != null && !mf2.isEmpty()) {
              byte[] blob2 = mf2.getBytes();
              String orgName2 = safeFileName(mf2.getOriginalFilename(), 50);
              String mime2 = (mf2.getContentType() == null) ? "" : mf2.getContentType();
              dtl.put("lgistItemPartImg2Nm", orgName2);
              dtl.put("lgistItemPartImg2Mime", mime2);
              @SuppressWarnings("unchecked")
              Map rawMap2 = (Map) dtl;
              rawMap2.put("lgistItemPartImg2", blob2);
              dtl.put("lgistItemPartImg2SetYn", "Y");
          } else {
              dtl.put("lgistItemPartImg2Nm", "");
              dtl.put("lgistItemPartImg2Mime", "");
              @SuppressWarnings("unchecked")
              Map rawMap2 = (Map) dtl;
              rawMap2.put("lgistItemPartImg2", null);
              dtl.put("lgistItemPartImg2SetYn", "Y".equalsIgnoreCase(dtl.get("imgDelYn2")) ? "Y" : "N");
          }

          String updCheck = dtl.get("updCheck");
          if ("D".equals(updCheck)) {
              result += cr10Mapper.deleteLgistItemPartImageDetail(dtl);
          } else {
              result += cr10Mapper.mergeLgistItemPartDetail(dtl);
          }
      }
      return result;
  }

  
  
  @Override
  public int updateLgistlistImage(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws IOException {
	assertLgistNotCostClosed(paramMap);
	Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
	Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>(){}.getType();


    List<Map<String, String>> tripRptS = gsonDtl.fromJson(paramMap.get("tripRptS"), dtlMap);

	// 1) 업로드 파일/seq 수신
	List<MultipartFile> files = mRequest.getFiles("lgistFiles");
	String[] seqArr = mRequest.getParameterValues("lgistFilesSeq");

	// 2) seq -> MultipartFile 매핑(Map)
	Map<String, MultipartFile> fileMap = new HashMap<>();
	if (files != null && seqArr != null) {
	    int n = Math.min(files.size(), seqArr.length);
	    for (int i = 0; i < n; i++) {
	        String seq = (seqArr[i] == null) ? "" : seqArr[i].trim();
	        MultipartFile mf = files.get(i);
	        if (seq.isEmpty() || mf == null || mf.isEmpty()) continue;
	        fileMap.put(seq, mf); // key = LGIST_NO_SEQ
	    }
	}
	


    // 설비별 PART LIST(BOM) 그룹 단독 저장 시에는 tripRptS/lgistFiles 없이 itemPartS만 전달됨
    String itemPartSRaw = paramMap.get("itemPartS");
    boolean hasItemPartS = itemPartSRaw != null && itemPartSRaw.trim().length() > 2; // "[]" 초과 시에만 실 데이터 있음

    // 자료가 하나도 없으면 PASS
    if ((tripRptS == null || tripRptS.isEmpty()) && fileMap.isEmpty() && !hasItemPartS) {
        return 9999; // 처리할 게 없음, 9999 프론트엔드에서 처리해야함
    }
    
	
    int result = 0;
    for (Map<String, String> dtl : tripRptS) {
    	dtl.put("userId", paramMap.get("userId"));
    	dtl.put("pgmId", paramMap.get("pgmId"));


        // dtl에서 매핑키(seq) 추출: 프론트에서 넣은 키명에 맞추세요
        // 보통 lgistNoSeq 또는 workRptNoSeq 중 하나로 들어옵니다.
        String seq = dtl.get("lgistNoSeq");
        if (seq == null || (seq == null || seq.trim().isEmpty())) {
            seq = dtl.get("workRptNoSeq"); // fallback
        }

        MultipartFile mf = (seq == null) ? null : fileMap.get(seq);

        if (mf != null && !mf.isEmpty()) {
            // BLOB 저장용 byte[]
            byte[] blob = mf.getBytes();

            // 파일명(컬럼 50자 제한 고려)
            String orgName = safeFileName(mf.getOriginalFilename(), 50);
            String mime = (mf.getContentType() == null) ? "" : mf.getContentType();

            // MyBatis 파라미터로 넘길 값 세팅
            // mapper XML에서 #{lgistItemImg, jdbcType=BLOB} 로 받도록
            dtl.put("lgistItemImgNm", orgName);
            dtl.put("lgistItemImgMime", mime);

            // Map<String,String>에는 byte[]를 put할 수 없습니다.
            // 해결: (A) Map<String,Object>로 바꾸거나, (B) 별도 파라미터 객체를 써야 합니다.
            // 아래는 최소 수정으로 가능한 방식: Map을 Object로 캐스팅해서 byte[]를 넣는 우회
            @SuppressWarnings("unchecked")
            Map raw = (Map) dtl;
            raw.put("lgistItemImg", blob);
        } else {
            // 파일이 없으면 이미지 컬럼은 넣지 않거나 null 처리
            // update일 경우 기존 BLOB 유지하려면 XML에서 <if test="lgistItemImg != null"> 처리 필요
            dtl.put("lgistItemImgNm", "");
            dtl.put("lgistItemImgMime", "");
            @SuppressWarnings("unchecked")
            Map raw = (Map) dtl;
            raw.put("lgistItemImg", null);
        }
        
    	String updCheck = dtl.get("updCheck").toString();
    	/* "updCheck" 값을 확인하여 */
    	if ("D".equals(updCheck)) {
    		result = cr10Mapper.deleteLgistItemImageDetail(dtl);
    	} else {
    		result = cr10Mapper.mergeLgistItemImageDetail(dtl);
    	}
    }

    result += processItemPartS(paramMap, mRequest, gsonDtl, dtlMap, null);


    return result;
  }
  
  
  @Override
  public int deleteLgistMast(Map<String, String> paramMap) throws Exception {
      assertApprovalEditable(paramMap);
      assertLgistNotCostClosed(paramMap);
	    //---------------------------------------------------------------
		//첨부 화일 권한체크  시작 -->삭제 권한 없으면 Exception, 관련 화일 전체 체크
	  	//   필수값 :  jobType, userId, comonCd
		//---------------------------------------------------------------
	    List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(paramMap);
	    HashMap<String, String> param = new HashMap<>();
	    param.put("jobType", "fileDelete");
		param.put("coCd", paramMap.get("coCd"));
	    param.put("userId", paramMap.get("userId"));
	    if (deleteFileList.size() > 0) {
		    for (Map<String, String> dtl : deleteFileList) {
					//접근 권한 없으면 Exception 발생
		            param.put("comonCd",  dtl.get("comonCd"));

					cm15Svc.selectFileAuthCheck(param);
			}
	    }
		//---------------------------------------------------------------
		//첨부 화일 권한체크 끝
		//---------------------------------------------------------------

		int result = cr10Mapper.deleteLgistDetailAll(paramMap);		// 물류상세삭제
		result += cr10Mapper.deleteLgistReqMapAll(paramMap);		// 발주요청 매핑(TB_CR11D04) 삭제
		result += cr10Mapper.deleteLgistMast(paramMap);				// 물류마스터삭제
		result += cr10Mapper.deleteTodoDetail(paramMap);			// 결재삭제
		result += cr10Mapper.deleteLgistItemDetailAll(paramMap);	// 출하설비List 삭제
		result += cr10Mapper.deleteLgistPartDetailAll(paramMap);	// partList 삭제
		result += cr10Mapper.deleteLgistItemPartDetailAll(paramMap);	// 설비별 partList(BOM) 삭제

		//---------------------------------------------------------------
		//첨부 화일 처리 시작  (처음 등록시에는 화일 삭제할게 없음)
		//---------------------------------------------------------------
		if (deleteFileList.size() > 0) {
		    for (Map<String, String> deleteDtl : deleteFileList) {
		    	String fileKey = deleteDtl.get("fileKey").toString();
			    cm08Svc.deleteFile( fileKey );
		    }
		}
		//---------------------------------------------------------------
		//첨부 화일 처리  끝
		//---------------------------------------------------------------
	    return result;
  }

  @Override
  public int updateTodoAppConfirm(Map<String, String> paramMap) throws Exception {
	  return cr10Mapper.updateTodoAppConfirm(paramMap);
  }

  @Override
  public List<Map<String, String>> selectLgistPartList(Map<String, String> paramMap) {
	  List<Map<String, String>> list = cr10Mapper.selectLgistPartList(paramMap);
	  String lgistNo = paramMap.get("lgistNo");
	  for (Map<String, String> row : list) {
	      String seq = row.get("lgistPartNoSeq");
	      String hasImg = row.get("hasImg");
	      if ("Y".equalsIgnoreCase(hasImg)) {
	          row.put("imgUrl", "/user/cr/cr10/partListImage?lgistNo=" + lgistNo + "&lgistPartNoSeq=" + seq);
	      } else {
	          row.put("imgUrl", "");
	      }
	  }
	  return list;
  }

  @Override
  public int updatePartListImage(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws IOException {
	assertLgistNotCostClosed(paramMap);
	Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
	Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>(){}.getType();

    List<Map<String, String>> partListS = gsonDtl.fromJson(paramMap.get("partListS"), dtlMap);

	List<MultipartFile> files = mRequest.getFiles("partFiles");
	String[] seqArr = mRequest.getParameterValues("partFilesSeq");

	Map<String, MultipartFile> fileMap = new HashMap<>();
	if (files != null && seqArr != null) {
	    int n = Math.min(files.size(), seqArr.length);
	    for (int i = 0; i < n; i++) {
	        String seq = (seqArr[i] == null) ? "" : seqArr[i].trim();
	        MultipartFile mf = files.get(i);
	        if (seq.isEmpty() || mf == null || mf.isEmpty()) continue;
	        fileMap.put(seq, mf); 
	    }
	}

    if ((partListS == null || partListS.isEmpty()) && fileMap.isEmpty()) {
        return 9999; 
    }
    
    int result = 0;
    for (Map<String, String> dtl : partListS) {
    	dtl.put("userId", paramMap.get("userId"));
    	dtl.put("pgmId", paramMap.get("pgmId"));

        String seq = dtl.get("lgistPartNoSeq");
        if (seq == null || (seq == null || seq.trim().isEmpty())) {
            seq = dtl.get("workRptNoSeq"); // fallback
        }

        MultipartFile mf = (seq == null) ? null : fileMap.get(seq);

        if (mf != null && !mf.isEmpty()) {
            byte[] blob = mf.getBytes();
            String orgName = safeFileName(mf.getOriginalFilename(), 50);
            String mime = (mf.getContentType() == null) ? "" : mf.getContentType();

            dtl.put("lgistPartImgNm", orgName);
            dtl.put("lgistPartImgMime", mime);

            @SuppressWarnings("unchecked")
            Map raw = (Map) dtl;
            raw.put("lgistPartImg", blob);
        } else {
            dtl.put("lgistPartImgNm", "");
            dtl.put("lgistPartImgMime", "");
            @SuppressWarnings("unchecked")
            Map raw = (Map) dtl;
            raw.put("lgistPartImg", null);
        }
        
    	String updCheck = dtl.get("updCheck").toString();
    	if ("D".equals(updCheck)) {
    		result = cr10Mapper.deleteLgistPartImageDetail(dtl);
    	} else {
    		result = cr10Mapper.mergeLgistPartImageDetail(dtl);
    	}
    }
	
    return result;
  }

  private List<Map<String, Object>> parseAndValidateReqList(Map<String, String> paramMap, Gson gsonDtl, Type dtlMap) {
    Map<String, Map<String, Object>> ordered = new LinkedHashMap<String, Map<String, Object>>();
    String rawArr = paramMap.get("reqNoArr");
    if (rawArr != null && !rawArr.trim().isEmpty() && !"\"\"".equals(rawArr.trim())) {
      List<Map<String, String>> parsed = gsonDtl.fromJson(rawArr, dtlMap);
      if (parsed != null) {
        for (Map<String, String> item : parsed) {
          if (item == null) continue;
          String reqNo = item.get("reqNo") == null ? "" : item.get("reqNo").trim();
          if (reqNo.isEmpty() || ordered.containsKey(reqNo)) continue;
          Map<String, Object> row = new HashMap<String, Object>();
          row.put("reqNo", reqNo);
          row.put("coCd", item.get("coCd"));
          row.put("ordrsNo", item.get("ordrsNo"));
          row.put("salesCd", item.get("salesCd"));
          ordered.put(reqNo, row);
        }
      }
    } else {
      String singleReqNo = paramMap.get("reqNo") == null ? "" : paramMap.get("reqNo").trim();
      if (!singleReqNo.isEmpty()) {
        for (String token : singleReqNo.split(",")) {
          String reqNo = token.trim();
          if (reqNo.isEmpty() || ordered.containsKey(reqNo)) continue;
          Map<String, Object> row = new HashMap<String, Object>();
          row.put("reqNo", reqNo);
          row.put("coCd", paramMap.get("coCd"));
          row.put("ordrsNo", paramMap.get("ordrsNo"));
          row.put("salesCd", paramMap.get("salesCd"));
          ordered.put(reqNo, row);
        }
      }
    }

    // Final Pre-Check: 연결된 각 발주요청서(TB_QM01M01) 실시간 존재 확인 및 메타 보강
    List<Map<String, Object>> validated = new ArrayList<Map<String, Object>>();
    int seq = 1;
    for (Map.Entry<String, Map<String, Object>> entry : ordered.entrySet()) {
      String reqNo = entry.getKey();
      Map<String, String> qParam = new HashMap<String, String>();
      qParam.put("reqNo", reqNo);
      Map<String, String> meta = cr10Mapper.selectQmReqMetaForLgist(qParam);
      if (meta == null) {
        throw new IllegalStateException("연결하려는 발주요청서(" + reqNo + ")가 존재하지 않거나 삭제되었습니다. 확인 후 다시 시도해 주세요.");
      }
      Map<String, Object> row = entry.getValue();
      row.put("reqSeq", seq++);
      if (row.get("coCd") == null || String.valueOf(row.get("coCd")).trim().isEmpty()) {
        row.put("coCd", meta.get("coCd") != null ? meta.get("coCd") : paramMap.get("coCd"));
      }
      if (row.get("salesCd") == null || String.valueOf(row.get("salesCd")).trim().isEmpty()) {
        row.put("salesCd", meta.get("salesCd"));
      }
      if (row.get("ordrsNo") == null || String.valueOf(row.get("ordrsNo")).trim().isEmpty()) {
        row.put("ordrsNo", meta.get("ordrsNo") != null ? meta.get("ordrsNo") : paramMap.get("ordrsNo"));
      }
      validated.add(row);
    }
    return validated;
  }

  private void saveLgistReqMappings(String lgistNo, List<Map<String, Object>> validatedReqList, Map<String, String> paramMap) {
    if (lgistNo == null || lgistNo.trim().isEmpty()) {
      return;
    }
    Map<String, String> delParam = new HashMap<String, String>();
    delParam.put("lgistNo", lgistNo);
    cr10Mapper.deleteLgistReqMapAll(delParam);

    if (validatedReqList == null || validatedReqList.isEmpty()) {
      return;
    }
    for (Map<String, Object> row : validatedReqList) {
      row.put("lgistNo", lgistNo);
      row.put("userId", paramMap.get("userId"));
      row.put("pgmId", paramMap.get("pgmId"));
      cr10Mapper.insertLgistReqMap(row);
    }
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public int updateLgistCompl(List<Map<String, String>> paramList) throws Exception {
    if (paramList == null || paramList.isEmpty()) {
      throw new IllegalArgumentException("처리할 물류요청 항목이 없습니다.");
    }

    // Final Pre-Check 1: 물류담당자(SPECRTS03) 실시간 권한 검증
    String allowedRaw = cr10Mapper.selectSpecrts03UserIds();
    Set<String> allowedUsers = new HashSet<String>();
    if (allowedRaw != null) {
      for (String token : allowedRaw.replace(" ", "").split(",")) {
        if (!token.trim().isEmpty()) {
          allowedUsers.add(token.trim());
        }
      }
    }

    List<String> lgistNoList = new ArrayList<String>();
    for (Map<String, String> item : paramList) {
      String userId = item == null || item.get("userId") == null ? "" : item.get("userId").trim();
      if (userId.isEmpty() || (!allowedUsers.isEmpty() && !allowedUsers.contains(userId))) {
        throw new IllegalStateException("물류담당자만 배송완료/완료취소 처리를 할 수 있습니다.");
      }
      String lgistNo = item.get("lgistNo") == null ? "" : item.get("lgistNo").trim();
      if (lgistNo.isEmpty()) {
        throw new IllegalArgumentException("물류번호가 누락된 항목이 있습니다.");
      }
      if (!lgistNoList.contains(lgistNo)) {
        lgistNoList.add(lgistNo);
      }
    }

    // Final Pre-Check 2: 대상 물류요청 및 수주 목표/기완료 누적 실적 실시간 DB 재조회
    Map<String, Object> budgetParam = new HashMap<String, Object>();
    budgetParam.put("lgistNoList", lgistNoList);
    List<Map<String, Object>> dbRows = cr10Mapper.selectLgistComplBudgetList(budgetParam);
    Map<String, Map<String, Object>> dbMap = new HashMap<String, Map<String, Object>>();
    for (Map<String, Object> r : dbRows) {
      String key = r.get("lgistNo") == null ? "" : String.valueOf(r.get("lgistNo")).trim();
      dbMap.put(key, r);
    }

    // 동일 배치 내 같은 수주(CO_CD|ORDRS_NO) 다건 완료 시 배치 합산 누적 추적
    Map<String, Long> batchPackAdd = new HashMap<String, Long>();
    Map<String, Long> batchLgistAdd = new HashMap<String, Long>();
    List<Map<String, String>> prepared = new ArrayList<Map<String, String>>();

    for (Map<String, String> raw : paramList) {
      String lgistNo = raw.get("lgistNo").trim();
      String status = raw.get("lgistComplYn") == null ? "" : raw.get("lgistComplYn").trim().toUpperCase();
      if (!"Y".equals(status) && !"N".equals(status)) {
        throw new IllegalArgumentException("잘못된 배송완료 상태값입니다. (" + lgistNo + ")");
      }
      Map<String, Object> dbRow = dbMap.get(lgistNo);
      if (dbRow == null) {
        throw new IllegalStateException("물류요청서(" + lgistNo + ")가 존재하지 않거나 삭제되었습니다. 재조회 후 확인해 주세요.");
      }
      String currentYn = dbRow.get("lgistComplYn") == null ? "N" : String.valueOf(dbRow.get("lgistComplYn")).trim().toUpperCase();
      String costCloseYn = dbRow.get("costCloseYn") == null ? "N" : String.valueOf(dbRow.get("costCloseYn")).trim().toUpperCase();
      if ("Y".equals(costCloseYn)) {
        throw new IllegalStateException("비용마감 처리된 물류요청서(" + lgistNo + ")는 완료취소할 수 없습니다. 비용마감취소 후 처리해 주세요.");
      }
      if ("Y".equals(status) && "Y".equals(currentYn)) {
        throw new IllegalStateException("이미 배송완료 처리된 물류요청서입니다. (" + lgistNo + ") 재조회 후 확인해 주세요.");
      }
      if ("N".equals(status) && !"Y".equals(currentYn)) {
        throw new IllegalStateException("아직 배송완료 처리되지 않은 물류요청서입니다. (" + lgistNo + ") 재조회 후 확인해 주세요.");
      }

      Map<String, String> saveRow = new HashMap<String, String>(raw);
      saveRow.put("lgistNo", lgistNo);
      saveRow.put("lgistComplYn", status);
      if (saveRow.get("pgmId") == null || saveRow.get("pgmId").trim().isEmpty()) {
        saveRow.put("pgmId", "CR1001M01");
      }

      if ("Y".equals(status)) {
        long packAmt = parseNonNegativeLong(raw.get("packAmt"), "포장비", lgistNo);
        long lgistAmt = parseNonNegativeLong(raw.get("lgistAmt"), "물류비", lgistNo);
        String coCd = dbRow.get("coCd") == null ? "" : String.valueOf(dbRow.get("coCd"));
        String ordrsNo = dbRow.get("ordrsNo") == null ? "" : String.valueOf(dbRow.get("ordrsNo"));
        String orderKey = coCd + "|" + ordrsNo;

        batchPackAdd.put(orderKey, (batchPackAdd.containsKey(orderKey) ? batchPackAdd.get(orderKey) : 0L) + packAmt);
        batchLgistAdd.put(orderKey, (batchLgistAdd.containsKey(orderKey) ? batchLgistAdd.get(orderKey) : 0L) + lgistAmt);
        saveRow.put("packAmt", String.valueOf(packAmt));
        saveRow.put("lgistAmt", String.valueOf(lgistAmt));
        saveRow.put("_orderKey", orderKey);
      } else {
        saveRow.put("packAmt", "0");
        saveRow.put("lgistAmt", "0");
        saveRow.put("overYn", "N");
        saveRow.put("lgistComplRmk", "");
      }
      prepared.add(saveRow);
    }

    // Final Pre-Check 3: 수주별 목표 대비 누적(기완료 + 금회배치) 초과 점검 (개별 + 합계, 목표 0원 = 목표 미설정 제외)
    int result = 0;
    for (Map<String, String> saveRow : prepared) {
      String lgistNo = saveRow.get("lgistNo");
      if ("Y".equals(saveRow.get("lgistComplYn"))) {
        Map<String, Object> dbRow = dbMap.get(lgistNo);
        String ordrsNo = dbRow.get("ordrsNo") == null ? "" : String.valueOf(dbRow.get("ordrsNo"));
        String orderKey = saveRow.get("_orderKey");

        long trgtPack = toLongSafe(dbRow.get("trgtPackAmt"));
        long trgtLgist = toLongSafe(dbRow.get("trgtLgistAmt"));
        long trgtTot = toLongSafe(dbRow.get("trgtTotAmt"));
        if (trgtTot <= 0L) {
          trgtTot = trgtPack + trgtLgist;
        }
        long prevPack = toLongSafe(dbRow.get("prevPackAmt"));
        long prevLgist = toLongSafe(dbRow.get("prevLgistAmt"));
        long cumPack = prevPack + (batchPackAdd.containsKey(orderKey) ? batchPackAdd.get(orderKey) : 0L);
        long cumLgist = prevLgist + (batchLgistAdd.containsKey(orderKey) ? batchLgistAdd.get(orderKey) : 0L);

        boolean packOver = (trgtPack > 0L) && (cumPack > trgtPack);
        boolean lgistOver = (trgtLgist > 0L) && (cumLgist > trgtLgist);
        boolean totOver = (trgtTot > 0L) && ((cumPack + cumLgist) > trgtTot);
        boolean noTargetOver = (trgtTot <= 0L) && ((cumPack + cumLgist) > 0L);
        boolean anyOver = packOver || lgistOver || totOver || noTargetOver;

        String rmk = saveRow.get("lgistComplRmk") == null ? "" : saveRow.get("lgistComplRmk").trim();
        if (anyOver && rmk.isEmpty()) {
          List<String> overParts = new ArrayList<String>();
          if (packOver) overParts.add("포장비 +" + String.format("%,d", (cumPack - trgtPack)) + "원");
          if (lgistOver) overParts.add("물류비 +" + String.format("%,d", (cumLgist - trgtLgist)) + "원");
          if (totOver) overParts.add("합계 +" + String.format("%,d", ((cumPack + cumLgist) - trgtTot)) + "원");
          if (noTargetOver) overParts.add("목표 미설정 집행 -" + String.format("%,d", (cumPack + cumLgist)) + "원");
          throw new IllegalArgumentException(
              "수주(" + ordrsNo + ") / 물류번호(" + lgistNo + ")의 목표비용을 초과했습니다("
              + String.join(", ", overParts) + "). 초과 사유를 반드시 입력해 주세요.");
        }
        saveRow.put("lgistComplRmk", rmk);
        saveRow.put("overYn", anyOver ? "Y" : "N");
      }
      int updated = cr10Mapper.updateLgistCompl(saveRow);
      if (updated == 0) {
        throw new IllegalStateException("물류요청서(" + lgistNo + ")가 비용마감 되었거나 상태가 변경되어 처리할 수 없습니다. 재조회 후 확인해 주세요.");
      }
      result += updated;
      syncSm22ChecklistForLgist(lgistNo, saveRow.get("lgistComplYn"), saveRow.get("userId"), saveRow.get("pgmId"));
    }
    return result;
  }

  private void syncSm22ChecklistForLgist(String lgistNo, String status, String userId, String pgmId) {
    Map<String, String> qParam = new HashMap<String, String>();
    qParam.put("lgistNo", lgistNo);
    List<Map<String, Object>> targets = cr10Mapper.selectSm22SyncTargetsByLgistNo(qParam);
    if (targets == null || targets.isEmpty()) {
      return;
    }
    for (Map<String, Object> t : targets) {
      String coCd = t.get("coCd") == null ? "" : String.valueOf(t.get("coCd")).trim();
      String reqNo = t.get("reqNo") == null ? "" : String.valueOf(t.get("reqNo")).trim();
      if (coCd.isEmpty() || reqNo.isEmpty()) {
        continue;
      }
      long totCnt = toLongSafe(t.get("totCnt"));
      long complCnt = toLongSafe(t.get("complCnt"));

      String syncAction;
      if (totCnt > 0L && complCnt >= totCnt) {
        syncAction = "DELIVERED";
      } else if (complCnt > 0L) {
        syncAction = "SHIPPED";
      } else {
        if ("Y".equalsIgnoreCase(status)) {
          continue;
        }
        syncAction = "CANCEL";
      }

      Map<String, String> syncParam = new HashMap<String, String>();
      syncParam.put("coCd", coCd);
      syncParam.put("reqNo", reqNo);
      syncParam.put("syncAction", syncAction);
      syncParam.put("userId", userId);
      syncParam.put("pgmId", (pgmId == null || pgmId.trim().isEmpty()) ? "CR1001M01" : pgmId);
      cr10Mapper.syncSm22ChecklistOnLgistCompl(syncParam);
    }
  }

  private long parseNonNegativeLong(String raw, String label, String lgistNo) {
    String s = raw == null ? "" : raw.replace(",", "").trim();
    if (s.isEmpty()) {
      throw new IllegalArgumentException(label + "를 반드시 입력해 주세요. (비용이 없는 경우 0 입력, 물류번호: " + lgistNo + ")");
    }
    try {
      long val = Long.parseLong(s);
      if (val < 0L) {
        throw new IllegalArgumentException(label + "는 0 이상이어야 합니다. (" + lgistNo + ")");
      }
      return val;
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException(label + "는 숫자만 입력해 주세요. (" + lgistNo + ")");
    }
  }

  private long toLongSafe(Object val) {
    if (val == null) return 0L;
    if (val instanceof Number) return ((Number) val).longValue();
    String s = String.valueOf(val).replace(",", "").trim();
    if (s.isEmpty()) return 0L;
    try {
      return Long.parseLong(s);
    } catch (NumberFormatException e) {
      return 0L;
    }
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public int updateLgistCost(List<Map<String, String>> paramList) throws Exception {
    if (paramList == null || paramList.isEmpty()) {
      throw new IllegalArgumentException("비용을 수정할 물류요청 항목이 없습니다.");
    }

    // Final Pre-Check 1: 물류담당자(SPECRTS03) 실시간 권한 검증
    String allowedRaw = cr10Mapper.selectSpecrts03UserIds();
    Set<String> allowedUsers = new HashSet<String>();
    if (allowedRaw != null) {
      for (String token : allowedRaw.replace(" ", "").split(",")) {
        if (!token.trim().isEmpty()) {
          allowedUsers.add(token.trim());
        }
      }
    }

    List<String> lgistNoList = new ArrayList<String>();
    for (Map<String, String> item : paramList) {
      String userId = item == null || item.get("userId") == null ? "" : item.get("userId").trim();
      if (userId.isEmpty() || (!allowedUsers.isEmpty() && !allowedUsers.contains(userId))) {
        throw new IllegalStateException("물류담당자만 포장비·물류비를 수정할 수 있습니다.");
      }
      String lgistNo = item.get("lgistNo") == null ? "" : item.get("lgistNo").trim();
      if (lgistNo.isEmpty()) {
        throw new IllegalArgumentException("물류번호가 누락된 항목이 있습니다.");
      }
      if (!lgistNoList.contains(lgistNo)) {
        lgistNoList.add(lgistNo);
      }
    }

    // Final Pre-Check 2: 대상 물류요청(배송완료 상태) 및 수주 목표/타 완료건 누적 실적 실시간 DB 재조회
    Map<String, Object> budgetParam = new HashMap<String, Object>();
    budgetParam.put("lgistNoList", lgistNoList);
    List<Map<String, Object>> dbRows = cr10Mapper.selectLgistComplBudgetList(budgetParam);
    Map<String, Map<String, Object>> dbMap = new HashMap<String, Map<String, Object>>();
    for (Map<String, Object> r : dbRows) {
      String key = r.get("lgistNo") == null ? "" : String.valueOf(r.get("lgistNo")).trim();
      dbMap.put(key, r);
    }

    Map<String, Long> batchPackAdd = new HashMap<String, Long>();
    Map<String, Long> batchLgistAdd = new HashMap<String, Long>();
    List<Map<String, String>> prepared = new ArrayList<Map<String, String>>();

    for (Map<String, String> raw : paramList) {
      String lgistNo = raw.get("lgistNo").trim();
      Map<String, Object> dbRow = dbMap.get(lgistNo);
      if (dbRow == null) {
        throw new IllegalStateException("물류요청서(" + lgistNo + ")가 존재하지 않거나 삭제되었습니다. 재조회 후 확인해 주세요.");
      }
      String currentYn = dbRow.get("lgistComplYn") == null ? "N" : String.valueOf(dbRow.get("lgistComplYn")).trim().toUpperCase();
      String costCloseYn = dbRow.get("costCloseYn") == null ? "N" : String.valueOf(dbRow.get("costCloseYn")).trim().toUpperCase();
      if ("Y".equals(costCloseYn)) {
        throw new IllegalStateException("비용마감 처리된 물류요청서(" + lgistNo + ")는 비용수정을 할 수 없습니다. 비용마감취소 후 처리해 주세요.");
      }
      if (!"Y".equals(currentYn)) {
        throw new IllegalStateException("배송완료 처리된 물류요청서만 비용수정이 가능합니다. (" + lgistNo + ")");
      }

      long packAmt = parseNonNegativeLong(raw.get("packAmt"), "포장비", lgistNo);
      long lgistAmt = parseNonNegativeLong(raw.get("lgistAmt"), "물류비", lgistNo);
      String coCd = dbRow.get("coCd") == null ? "" : String.valueOf(dbRow.get("coCd"));
      String ordrsNo = dbRow.get("ordrsNo") == null ? "" : String.valueOf(dbRow.get("ordrsNo"));
      String orderKey = coCd + "|" + ordrsNo;

      batchPackAdd.put(orderKey, (batchPackAdd.containsKey(orderKey) ? batchPackAdd.get(orderKey) : 0L) + packAmt);
      batchLgistAdd.put(orderKey, (batchLgistAdd.containsKey(orderKey) ? batchLgistAdd.get(orderKey) : 0L) + lgistAmt);

      Map<String, String> saveRow = new HashMap<String, String>(raw);
      saveRow.put("lgistNo", lgistNo);
      saveRow.put("packAmt", String.valueOf(packAmt));
      saveRow.put("lgistAmt", String.valueOf(lgistAmt));
      if (saveRow.get("pgmId") == null || saveRow.get("pgmId").trim().isEmpty()) {
        saveRow.put("pgmId", "CR1001P01");
      }
      saveRow.put("_orderKey", orderKey);
      prepared.add(saveRow);
    }

    // Final Pre-Check 3: 수주별 목표 대비 누적(타 완료건 + 금회 수정액) 초과 점검
    int result = 0;
    for (Map<String, String> saveRow : prepared) {
      String lgistNo = saveRow.get("lgistNo");
      Map<String, Object> dbRow = dbMap.get(lgistNo);
      String ordrsNo = dbRow.get("ordrsNo") == null ? "" : String.valueOf(dbRow.get("ordrsNo"));
      String orderKey = saveRow.get("_orderKey");

      long trgtPack = toLongSafe(dbRow.get("trgtPackAmt"));
      long trgtLgist = toLongSafe(dbRow.get("trgtLgistAmt"));
      long trgtTot = toLongSafe(dbRow.get("trgtTotAmt"));
      if (trgtTot <= 0L) {
        trgtTot = trgtPack + trgtLgist;
      }
      long prevPack = toLongSafe(dbRow.get("prevPackAmt"));
      long prevLgist = toLongSafe(dbRow.get("prevLgistAmt"));
      long cumPack = prevPack + (batchPackAdd.containsKey(orderKey) ? batchPackAdd.get(orderKey) : 0L);
      long cumLgist = prevLgist + (batchLgistAdd.containsKey(orderKey) ? batchLgistAdd.get(orderKey) : 0L);

      boolean packOver = (trgtPack > 0L) && (cumPack > trgtPack);
      boolean lgistOver = (trgtLgist > 0L) && (cumLgist > trgtLgist);
      boolean totOver = (trgtTot > 0L) && ((cumPack + cumLgist) > trgtTot);
      boolean noTargetOver = (trgtTot <= 0L) && ((cumPack + cumLgist) > 0L);
      boolean anyOver = packOver || lgistOver || totOver || noTargetOver;

      String rmk = saveRow.get("lgistComplRmk") == null ? "" : saveRow.get("lgistComplRmk").trim();
      if (anyOver && rmk.isEmpty()) {
        List<String> overParts = new ArrayList<String>();
        if (packOver) overParts.add("포장비 +" + String.format("%,d", (cumPack - trgtPack)) + "원");
        if (lgistOver) overParts.add("물류비 +" + String.format("%,d", (cumLgist - trgtLgist)) + "원");
        if (totOver) overParts.add("합계 +" + String.format("%,d", ((cumPack + cumLgist) - trgtTot)) + "원");
        if (noTargetOver) overParts.add("목표 미설정 집행 -" + String.format("%,d", (cumPack + cumLgist)) + "원");
        throw new IllegalArgumentException(
            "수주(" + ordrsNo + ") / 물류번호(" + lgistNo + ")의 목표비용을 초과했습니다("
            + String.join(", ", overParts) + "). 초과 사유를 반드시 입력해 주세요.");
      }
      saveRow.put("lgistComplRmk", rmk);
      saveRow.put("overYn", anyOver ? "Y" : "N");
      int updated = cr10Mapper.updateLgistCost(saveRow);
      if (updated == 0) {
        throw new IllegalStateException("물류요청서(" + lgistNo + ")가 비용마감 되었거나 상태가 변경되어 비용수정을 할 수 없습니다. 재조회 후 확인해 주세요.");
      }
      result += updated;
    }
    return result;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  @SuppressWarnings("unchecked")
  public Map<String, Object> updateLgistCostClose(Map<String, Object> paramMap) throws Exception {
    if (paramMap == null) {
      throw new IllegalArgumentException("비용마감 처리 요청 데이터가 없습니다.");
    }
    String userId = paramMap.get("userId") == null ? "" : String.valueOf(paramMap.get("userId")).trim();
    assertSpecrts03User(userId, "비용마감/비용마감취소 처리를");

    String costCloseYn = paramMap.get("costCloseYn") == null ? "" : String.valueOf(paramMap.get("costCloseYn")).trim().toUpperCase();
    if (!"Y".equals(costCloseYn) && !"N".equals(costCloseYn)) {
      throw new IllegalArgumentException("잘못된 비용마감 상태값입니다.");
    }
    String pgmId = paramMap.get("pgmId") == null || String.valueOf(paramMap.get("pgmId")).trim().isEmpty()
        ? "CR1002M01" : String.valueOf(paramMap.get("pgmId")).trim();

    List<String> lgistNoList = new ArrayList<String>();
    Object rawLgistNos = paramMap.get("lgistNoList");
    if (rawLgistNos instanceof List) {
      for (Object o : (List<?>) rawLgistNos) {
        String s = o == null ? "" : String.valueOf(o).trim();
        if (!s.isEmpty() && !lgistNoList.contains(s)) {
          lgistNoList.add(s);
        }
      }
    }

    List<Map<String, String>> ordrsList = new ArrayList<Map<String, String>>();
    Object rawOrdrsList = paramMap.get("ordrsList");
    if (lgistNoList.isEmpty() && rawOrdrsList instanceof List) {
      Set<String> seenOrd = new HashSet<String>();
      for (Object o : (List<?>) rawOrdrsList) {
        if (!(o instanceof Map)) continue;
        Map<?, ?> m = (Map<?, ?>) o;
        String coCd = m.get("coCd") == null ? "" : String.valueOf(m.get("coCd")).trim();
        String ordrsNo = m.get("ordrsNo") == null ? "" : String.valueOf(m.get("ordrsNo")).trim();
        if (coCd.isEmpty() || ordrsNo.isEmpty()) continue;
        String key = coCd + "|" + ordrsNo;
        if (!seenOrd.contains(key)) {
          seenOrd.add(key);
          Map<String, String> ord = new HashMap<String, String>();
          ord.put("coCd", coCd);
          ord.put("ordrsNo", ordrsNo);
          ordrsList.add(ord);
        }
      }
    }

    if (lgistNoList.isEmpty() && ordrsList.isEmpty()) {
      throw new IllegalArgumentException("처리할 대상 행을 선택해 주세요.");
    }

    // Final Pre-Check: 실시간 DB 대상 재조회
    Map<String, Object> queryParam = new HashMap<String, Object>();
    boolean directByLgist = !lgistNoList.isEmpty();
    if (directByLgist) {
      queryParam.put("lgistNoList", lgistNoList);
    } else {
      queryParam.put("ordrsList", ordrsList);
      queryParam.put("strtDt", paramMap.get("strtDt") == null ? "" : String.valueOf(paramMap.get("strtDt")).trim());
      queryParam.put("endDt", paramMap.get("endDt") == null ? "" : String.valueOf(paramMap.get("endDt")).trim());
    }

    List<Map<String, Object>> dbRows = cr10Mapper.selectLgistListForCostClose(queryParam);
    if (dbRows == null || dbRows.isEmpty()) {
      throw new IllegalStateException(directByLgist
          ? "선택한 물류요청서가 존재하지 않거나 삭제되었습니다. 재조회 후 확인해 주세요."
          : "선택한 수주의 해당 완료일자 기간에 배송완료된 물류요청서가 없습니다. 재조회 후 확인해 주세요.");
    }

    if (directByLgist) {
      Map<String, Map<String, Object>> dbMap = new HashMap<String, Map<String, Object>>();
      for (Map<String, Object> r : dbRows) {
        String key = r.get("lgistNo") == null ? "" : String.valueOf(r.get("lgistNo")).trim();
        dbMap.put(key, r);
      }
      for (String ln : lgistNoList) {
        Map<String, Object> row = dbMap.get(ln);
        if (row == null) {
          throw new IllegalStateException("물류요청서(" + ln + ")가 존재하지 않거나 삭제되었습니다. 재조회 후 확인해 주세요.");
        }
        String complYn = row.get("lgistComplYn") == null ? "N" : String.valueOf(row.get("lgistComplYn")).trim().toUpperCase();
        if (!"Y".equals(complYn)) {
          throw new IllegalStateException("배송완료 처리되지 않은 물류요청서(" + ln + ")는 비용마감/취소 처리할 수 없습니다.");
        }
      }
    }

    List<String> targetLgistNos = new ArrayList<String>();
    int skippedCnt = 0;
    for (Map<String, Object> row : dbRows) {
      String ln = row.get("lgistNo") == null ? "" : String.valueOf(row.get("lgistNo")).trim();
      String complYn = row.get("lgistComplYn") == null ? "N" : String.valueOf(row.get("lgistComplYn")).trim().toUpperCase();
      String curCloseYn = row.get("costCloseYn") == null ? "N" : String.valueOf(row.get("costCloseYn")).trim().toUpperCase();
      if (!"Y".equals(complYn)) {
        skippedCnt++;
        continue;
      }
      if ("Y".equals(costCloseYn) && "Y".equals(curCloseYn)) {
        skippedCnt++;
        continue;
      }
      if ("N".equals(costCloseYn) && !"Y".equals(curCloseYn)) {
        skippedCnt++;
        continue;
      }
      targetLgistNos.add(ln);
    }

    if (targetLgistNos.isEmpty()) {
      if ("Y".equals(costCloseYn)) {
        throw new IllegalStateException("선택한 자료가 이미 모두 비용마감 처리되어 있습니다.");
      }
      throw new IllegalStateException("선택한 자료 중 비용마감 처리된 건이 없습니다.");
    }

    int processedCnt = 0;
    for (String ln : targetLgistNos) {
      Map<String, String> updParam = new HashMap<String, String>();
      updParam.put("lgistNo", ln);
      updParam.put("costCloseYn", costCloseYn);
      updParam.put("userId", userId);
      updParam.put("pgmId", pgmId);
      int updated = cr10Mapper.updateLgistCostClose(updParam);
      if (updated == 0) {
        throw new IllegalStateException("물류요청서(" + ln + ")의 상태가 다른 사용자에 의해 변경되었습니다. 재조회 후 다시 시도해 주세요.");
      }
      processedCnt += updated;
    }

    String actionNm = "Y".equals(costCloseYn) ? "비용마감" : "비용마감취소";
    String msg = "총 " + processedCnt + "건의 물류요청서가 " + actionNm + " 처리되었습니다.";
    if (skippedCnt > 0) {
      msg += " (" + ("Y".equals(costCloseYn) ? "기마감 " : "미마감 ") + skippedCnt + "건 제외)";
    }

    Map<String, Object> rtn = new HashMap<String, Object>();
    rtn.put("processedCnt", processedCnt);
    rtn.put("skippedCnt", skippedCnt);
    rtn.put("lgistNoList", targetLgistNos);
    rtn.put("resultMessage", msg);
    return rtn;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public int saveLgistComplWithFiles(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
    if (paramMap == null) {
      throw new IllegalArgumentException("배송완료 처리 데이터가 없습니다.");
    }
    Gson gson = new GsonBuilder().disableHtmlEscaping().create();
    Type listType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
    List<Map<String, String>> items = gson.fromJson(paramMap.get("itemsJson"), listType);
    int result = updateLgistCompl(items);
    processLgistFileGroups(paramMap, mRequest, false);
    return result;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public int saveLgistCostWithFiles(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
    if (paramMap == null) {
      throw new IllegalArgumentException("비용수정 처리 데이터가 없습니다.");
    }
    Gson gson = new GsonBuilder().disableHtmlEscaping().create();
    Type listType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
    List<Map<String, String>> items = gson.fromJson(paramMap.get("itemsJson"), listType);
    int result = updateLgistCost(items);
    processLgistFileGroups(paramMap, mRequest, false);
    return result;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public int saveLgistFiles(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
    if (paramMap == null) {
      throw new IllegalArgumentException("첨부파일 저장 요청 데이터가 없습니다.");
    }
    String userId = paramMap.get("userId") == null ? "" : paramMap.get("userId").trim();
    assertSpecrts03User(userId, "물류 참고자료 첨부파일을 저장");
    int changed = processLgistFileGroups(paramMap, mRequest, true);
    if (changed == 0) {
      throw new IllegalArgumentException("추가하거나 삭제할 첨부파일이 없습니다.");
    }
    return changed;
  }

  private int processLgistFileGroups(Map<String, String> paramMap, MultipartHttpServletRequest mRequest, boolean requireTargetCheck) throws Exception {
    if (paramMap == null || mRequest == null) {
      return 0;
    }
    String rawGroups = paramMap.get("fileGroupsJson");
    if (rawGroups == null || rawGroups.trim().isEmpty() || "[]".equals(rawGroups.trim())) {
      return 0;
    }
    Gson gson = new GsonBuilder().disableHtmlEscaping().create();
    Type groupListType = new TypeToken<ArrayList<Map<String, Object>>>() {}.getType();
    List<Map<String, Object>> groups = gson.fromJson(rawGroups, groupListType);
    if (groups == null || groups.isEmpty()) {
      return 0;
    }

    String userId = paramMap.get("userId") == null ? "" : paramMap.get("userId").trim();
    String fixedFolderCd = cr10Mapper.selectDefaultLgistFileFolderCd();
    fixedFolderCd = fixedFolderCd == null ? "" : fixedFolderCd.trim();
    int totalProcessed = 0;

    for (Map<String, Object> grp : groups) {
      if (grp == null) continue;
      String fileTrgtKey = grp.get("fileTrgtKey") == null ? "" : String.valueOf(grp.get("fileTrgtKey")).trim();
      String lgistNo = grp.get("lgistNo") == null ? "" : String.valueOf(grp.get("lgistNo")).trim();
      String coCd = grp.get("coCd") == null ? "" : String.valueOf(grp.get("coCd")).trim();
      String comonCd = !fixedFolderCd.isEmpty()
          ? fixedFolderCd
          : (grp.get("comonCd") == null ? "" : String.valueOf(grp.get("comonCd")).trim());
      String fileField = grp.get("fileField") == null ? "" : String.valueOf(grp.get("fileField")).trim();

      List<MultipartFile> uploadFiles = fileField.isEmpty()
          ? Collections.<MultipartFile>emptyList()
          : mRequest.getFiles(fileField);
      List<MultipartFile> nonEmptyUploads = new ArrayList<MultipartFile>();
      if (uploadFiles != null) {
        for (MultipartFile mf : uploadFiles) {
          if (mf != null && !mf.isEmpty()) {
            nonEmptyUploads.add(mf);
          }
        }
      }

      List<String> deleteFileKeys = new ArrayList<String>();
      Object rawDel = grp.get("deleteFileArr");
      if (rawDel instanceof List) {
        for (Object dk : (List<?>) rawDel) {
          String fk = dk == null ? "" : String.valueOf(dk).trim();
          if (!fk.isEmpty() && !deleteFileKeys.contains(fk)) {
            deleteFileKeys.add(fk);
          }
        }
      }

      if (nonEmptyUploads.isEmpty() && deleteFileKeys.isEmpty()) {
        continue;
      }

      // Final Pre-Check: 대상 물류요청서 실시간 존재 확인 및 CO_CD/FILE_TRGT_KEY 보강
      Map<String, String> lockQ = new HashMap<String, String>();
      lockQ.put("fileTrgtKey", fileTrgtKey);
      lockQ.put("lgistNo", lgistNo);
      Map<String, Object> dbRow = cr10Mapper.selectLgistLockStatus(lockQ);
      if (dbRow == null) {
        if (requireTargetCheck) {
          throw new IllegalStateException("대상 물류요청서(" + (lgistNo.isEmpty() ? fileTrgtKey : lgistNo) + ")가 존재하지 않거나 삭제되었습니다.");
        }
        continue;
      }
      if (fileTrgtKey.isEmpty() && dbRow.get("fileTrgtKey") != null) {
        fileTrgtKey = String.valueOf(dbRow.get("fileTrgtKey")).trim();
      }
      if (coCd.isEmpty() && dbRow.get("coCd") != null) {
        coCd = String.valueOf(dbRow.get("coCd")).trim();
      }

      // 1) 업로드 권한 검증 (CM15)
      if (!nonEmptyUploads.isEmpty()) {
        if (comonCd.isEmpty()) {
          throw new IllegalArgumentException("첨부파일 저장 폴더를 선택해 주세요.");
        }
        HashMap<String, String> authParam = new HashMap<String, String>();
        authParam.put("userId", userId);
        authParam.put("coCd", coCd);
        authParam.put("comonCd", comonCd);
        authParam.put("jobType", "fileUp");
        cm15Svc.selectFileAuthCheck(authParam);
      }

      // 2) 삭제 권한 검증 (CM15)
      for (String fileKey : deleteFileKeys) {
        Map<String, String> fileInfo = cm08Svc.selectFileInfo(fileKey);
        if (fileInfo == null || fileInfo.isEmpty()) {
          throw new IllegalStateException("삭제하려는 첨부파일(" + fileKey + ")이 이미 삭제되었거나 존재하지 않습니다.");
        }
        HashMap<String, String> delAuthParam = new HashMap<String, String>();
        delAuthParam.put("userId", userId);
        delAuthParam.put("coCd", coCd);
        delAuthParam.put("comonCd", fileInfo.get("comonCd"));
        delAuthParam.put("jobType", "fileDelete");
        cm15Svc.selectFileAuthCheck(delAuthParam);
      }

      // 3) 업로드 실행 (CM08 공용 서비스 호출 — fileTrgtTyp = CR1001P01 동일 규격)
      if (!nonEmptyUploads.isEmpty()) {
        HashMap<String, String> upParam = new HashMap<String, String>();
        upParam.put("userId", userId);
        upParam.put("coCd", coCd);
        upParam.put("comonCd", comonCd);
        upParam.put("fileTrgtTyp", "CR1001P01");
        upParam.put("fileTrgtKey", fileTrgtKey);
        MultipartHttpServletRequest scopedReq = wrapMultipartFilesAsDefault(mRequest, nonEmptyUploads);
        totalProcessed += cm08Svc.uploadFile(upParam, scopedReq);
      }

      // 4) 삭제 실행 (CM08 공용 서비스 호출)
      for (String fileKey : deleteFileKeys) {
        totalProcessed += cm08Svc.deleteFile(fileKey);
      }
    }

    return totalProcessed;
  }

  private MultipartHttpServletRequest wrapMultipartFilesAsDefault(
      final MultipartHttpServletRequest delegate,
      final List<MultipartFile> scopedFiles) {
    return (MultipartHttpServletRequest) Proxy.newProxyInstance(
        MultipartHttpServletRequest.class.getClassLoader(),
        new Class<?>[] { MultipartHttpServletRequest.class },
        new InvocationHandler() {
          @Override
          public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if ("getFiles".equals(name) && args != null && args.length == 1 && "files".equals(args[0])) {
              return scopedFiles;
            }
            if ("getFile".equals(name) && args != null && args.length == 1 && "files".equals(args[0])) {
              return scopedFiles.isEmpty() ? null : scopedFiles.get(0);
            }
            try {
              return method.invoke(delegate, args);
            } catch (java.lang.reflect.InvocationTargetException ite) {
              throw ite.getTargetException();
            }
          }
        });
  }

  @Override
  public List<Map<String, Object>> selectOrdrsLgistCostSummary(Map<String, String> paramMap) {
    return cr10Mapper.selectOrdrsLgistCostSummary(paramMap);
  }

  @Override
  public List<Map<String, Object>> selectOrdrsLgistCostDetail(Map<String, String> paramMap) {
    return cr10Mapper.selectOrdrsLgistCostDetail(paramMap);
  }

  @Override
  public List<Map<String, Object>> selectOrdrsLgistTargetDetail(Map<String, String> paramMap) {
    return cr10Mapper.selectOrdrsLgistTargetDetail(paramMap);
  }

}



