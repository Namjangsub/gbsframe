package com.dksys.biz.user.wb.wb21.service.impl;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.admin.cm.cm08.service.CM08Svc;
import com.dksys.biz.admin.cm.cm15.service.CM15Svc;
import com.dksys.biz.user.qm.qm01.mapper.QM01Mapper;
import com.dksys.biz.user.wb.wb21.mapper.WB21Mapper;
import com.dksys.biz.user.wb.wb21.service.WB21Svc;
import com.dksys.biz.user.wb.wb22.service.WB22Svc;
import com.dksys.biz.util.ExceptionThrower;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

@Service
@Transactional(rollbackFor = Exception.class)
public class WB21SvcImpl implements WB21Svc {
    
    @Autowired
    WB21Mapper wb21Mapper;

    @Autowired
    CM15Svc cm15Svc;

    @Autowired
    CM08Svc cm08Svc;
    
    @Autowired
    QM01Mapper QM01Mapper;

    @Autowired
    WB21Svc wb21Svc;

    @Autowired
    WB22Svc wb22Svc;
    

    @Autowired
    ExceptionThrower thrower;
    
    @Override
    public List<Map<String, String>> selectMaxSjNo(Map<String, String> paramMap) {
  		return wb21Mapper.selectMaxSjNo(paramMap);
    }
    
    @Override
    public List<Map<String, String>> selectSalesCodeCheck(Map<String, String> paramMap) {
  		return wb21Mapper.selectSalesCodeCheck(paramMap);
    }
    
    @Override
    public List<Map<String, String>> selectCodeList(Map<String, String> paramMap) {
  		return wb21Mapper.selectCodeList(paramMap);
    }
    
    @Override
	public int selectSjListCount(Map<String, String> paramMap) {
		return wb21Mapper.selectSjListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectSjList(Map<String, String> paramMap) {
		return wb21Mapper.selectSjList(paramMap);
	}

	// 과제일괄확정부분
	@Override
	public int ModalsjnoconfirmListCount(Map<String, String> paramMap) {
		return wb21Mapper.ModalsjnoconfirmListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> ModalsjnoconfirmList(Map<String, String> paramMap) {
		return wb21Mapper.ModalsjnoconfirmList(paramMap);
	}

	// 과제일괄확정
	@Override
	public int confirm_wb21(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>(){}.getType();
		HashMap<String, String> param = new HashMap<>();
		param.put("userId", paramMap.get("userId"));
		param.put("comonCd", paramMap.get("comonCd"));  //프로트엔드에 넘어온 화일 저장 위치 정보
		
		//데이터처리 시작
		int result = 0;

		//상세수정
		List<Map<String, String>> dtlParam = gsonDtl.fromJson(paramMap.get("detailArr"), dtlMap);
	    for (Map<String, String> dtl : dtlParam) {
	    	//반복문에서는 각 맵(dtl)에 "userId"와 "pgmId"를 추가
			//dtl.put("userId", paramMap.get("userId"));
	    	//dtl.put("pgmId", paramMap.get("pgmId"));
			
			String dataChk = dtl.get("dataChk").toString();	    	
			//"dataChk" 값을 확인하여 "I"인 경우 세부정보를 삽입
	    	if ("U".equals(dataChk)) {
				//데이터 처리
				result = wb21Mapper.confirm_wb21(dtl);
	    	} 
	    }
		//데이터 처리 끝
		return result;
	}
	// 과제일괄확정부분 끝

	// 과제복사
	@Override
	public int ModalsjnocopyListCount(Map<String, String> paramMap) {
		return wb21Mapper.ModalsjnocopyListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> ModalsjnocopyList(Map<String, String> paramMap) {
		return wb21Mapper.ModalsjnocopyList(paramMap);
	}

	@Override
	public int copy_wb21(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>(){}.getType();
		HashMap<String, String> param = new HashMap<>();
		param.put("userId", paramMap.get("userId"));
		
		//데이터처리 시작
		int result = 0;

		//상세수정
		List<Map<String, String>> dtlParam = gsonDtl.fromJson(paramMap.get("detailArr"), dtlMap);
	    for (Map<String, String> dtl : dtlParam) {
	    	//반복문에서는 각 맵(dtl)에 "userId"와 "pgmId"를 추가
			//dtl.put("userId", paramMap.get("userId"));
	    	//dtl.put("pgmId", paramMap.get("pgmId"));
			
			String dataChk = dtl.get("dataChk").toString();	    	
			//"dataChk" 값을 확인하여 "I"인 경우 세부정보를 삽입
	    	if ("I".equals(dataChk)) {
	    		dtl.put("coCd", paramMap.get("coCd_PS"));
				//데이터 처리
	    		result = wb21Mapper.delete_wb21(dtl);
				result = wb21Mapper.copy_wb21(dtl);
	    	} 
	    }
		//데이터 처리 끝
		return result;
	}
	// 과제복사 끝
	
	@Override
	public List<Map<String, String>> deleteSjListChk(Map<String, String> paramMap) {
		return wb21Mapper.deleteSjListChk(paramMap);
	}
	
	@Override
	public int deleteSjList(Map<String, String> paramMap) {
		int result = wb21Mapper.deleteSjList(paramMap);
		return result;
	}
	
	@Override
	public int sjInsert(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {

		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

		//--------------------------------------------------------------- 
		//첨부 화일 처리 권한체크 시작 -->파일 업로드, 삭제 권한 없으면 Exception 처리 됨
	  	//   필수값 :  jobType, userId, comonCd
		//---------------------------------------------------------------  
		List<Map<String, String>> uploadFileArr = gsonDtl.fromJson(paramMap.get("uploadFileArr"), dtlMap);
		if (uploadFileArr != null && uploadFileArr.size() > 0) {
				//접근 권한 없으면 Exception 발생
				paramMap.put("jobType", "fileUp");
				cm15Svc.selectFileAuthCheck(paramMap);
		}
		//---------------------------------------------------------------  
		//첨부 화일 권한체크  끝 
		//--------------------------------------------------------------- 
	
		int fileTrgtKey = wb21Mapper.selectSjSeqNext(paramMap);
		paramMap.put("fileTrgtKey", Integer.toString(fileTrgtKey));

		int result = wb21Mapper.sjInsert(paramMap);
	    return result;
	}
    
	@Override
	public int sjUpdate(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gson = new Gson(); 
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
		if (uploadFileList == null) {
			uploadFileList = new ArrayList<>();
		}
		if (uploadFileList.size() > 0) {
				//접근 권한 없으면 Exception 발생 (jobType, userId, comonCd 3개 필수값 필요)
				param.put("jobType", "fileUp");
				cm15Svc.selectFileAuthCheck(param);
		}
		String[] deleteFileArr = gsonDtl.fromJson(paramMap.get("deleteFileArr"), String[].class);
		List<String> deleteFileList = (deleteFileArr != null) ? Arrays.asList(deleteFileArr) : new ArrayList<>();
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
		
		
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0 ) {
	        for (Map<String, String> sharngMap : sharngArr) {
	            try {
	            	wb21Mapper.insertSjDtlList(sharngMap);
	            } catch (Exception e) {
	                System.out.println("error2"+e.getMessage());
	            }
	        }
		}

		int result = wb21Mapper.sjUpdate(paramMap);
	    
		//---------------------------------------------------------------  
		//첨부 화일 처리 시작 
		//---------------------------------------------------------------  
	    if (uploadFileList.size() > 0) {
		    paramMap.put("fileTrgtTyp", paramMap.get("pgmId"));
		    paramMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
		    cm08Svc.uploadFile(paramMap, mRequest);
	    }
	    
	    for(String fileKey : deleteFileList) {
	    	cm08Svc.deleteFile(fileKey);
	    }
		//---------------------------------------------------------------  
		//첨부 화일 처리  끝 
		//---------------------------------------------------------------  

		// 일정예외사항(PLANEXCEPT01 외) 저장 시 제외 단계 일정/담당자/세부TASK 정리 (문제 등록 TASK 보존)
		String[] mainInfo = resolveMainCoCdSalesCd(paramMap);
		wb22Svc.cleanupPlanExceptExcludedStages(
				mainInfo[0], mainInfo[1], paramMap.get("planExcept"),
				paramMap.get("userId"), paramMap.get("pgmId"));

		result += syncSjUpdateTargets(paramMap);
	    
	    return result;
	}
	
	@Override
	public List<Map<String, String>> selectSjDtlList(Map<String, String> paramMap) {
		return wb21Mapper.selectSjDtlList(paramMap);
	}
	
	@Override
	public Map<String, String> selectSjInfo(Map<String, String> paramMap) {
		return wb21Mapper.selectSjInfo(paramMap);
	}
	
	@Override
	public int sjConfirmY(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
	
        // 확정전 수정자료 자동 저장후 확정 처리함. (수정 + 확정)
        int sjUpdate = sjUpdate(paramMap, mRequest);

        Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		//---------------------------------------------------------------
		//공유처리[]
		//---------------------------------------------------------------
		//공유
			
		String pgParam1 = "{\"pgmId\":\""+ paramMap.get("pgmId") +"\",";
		pgParam1 += "\"fileTrgtKey\":\""+ paramMap.get("fileTrgtKey") +"\","; 
		pgParam1 += "\"coCd\":\""+ paramMap.get("coCd") +"\","; 
		pgParam1 += "\"sjNo\":\""+ paramMap.get("sjNo") +"\","; 
		pgParam1 += "\"verNo\":\""+ paramMap.get("verNo") +"\",";
		pgParam1 += "\"ordrsNo\":\""+ paramMap.get("userId") +"\"}";
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowSharngListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0 ) {
			int i = 0;
			QM01Mapper.deleteSJApprovalList1(sharngArr.get(0));
			for (Map<String, String> sharngMap : sharngArr) {
				try {	 
					sharngMap.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
					sharngMap.put("pgmId", paramMap.get("pgmId"));
					sharngMap.put("userId", paramMap.get("userId"));
					sharngMap.put("sanCtnSn",Integer.toString(i+1));
					sharngMap.put("pgParam", pgParam1);
					QM01Mapper.insertWbsSharngList(sharngMap);       		
					i++;
				} catch (Exception e) {
					System.out.println("error2"+e.getMessage());
				}
			}
		}
			  
	
		int result = wb21Mapper.sjConfirmY(paramMap);
		result = wb21Mapper.sjCloseY(paramMap);
		result += syncSjConfirmYTargets(paramMap);
	    return result;
	}
	
	@Override
	public int sjConfirmN(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		int result = doSjConfirmN(paramMap);
		result += syncSjConfirmNTargets(paramMap);
	    return result;
	}

	private int doSjConfirmN(Map<String, String> paramMap) {
		int result = wb21Mapper.sjConfirmN(paramMap);
		result = wb21Mapper.sjCloseN(paramMap);
		return result;
	}
	
	@Override
	public int sjVerUpInsert(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
	
		int fileTrgtKey = wb21Mapper.selectSjSeqNext(paramMap);
		paramMap.put("fileTrgtKey", Integer.toString(fileTrgtKey));

		//기존건 확정해제 (동시처리 대상 설비의 확정해제는 syncSjVerUpTargets 에서 설비별로 처리)
		doSjConfirmN(paramMap);
			
		Gson gson = new Gson(); 
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0 ) {
	        for (Map<String, String> sharngMap : sharngArr) {
	            try {
            	    wb21Mapper.insertSjDtlList(sharngMap);
	            } catch (Exception e) {
	                System.out.println("error2"+e.getMessage());
	            }
	        }
		}
		
		
		if((paramMap.get("sjRmk")).equals("null")) {
			paramMap.put("sjRmk", "");
		}
		
		System.out.println("@@@@@"+paramMap.get("closeYn"));
		System.out.println("!!!!!"+paramMap.get("closeYn"));
		
		int result = wb21Mapper.sjInsert(paramMap);
		if(result != 0) {
			String verUpReason = paramMap.get("verUpReason");
			if ("MANUAL_YN".equals(paramMap.get("verUpReasonType")) && verUpReason != null && !verUpReason.trim().isEmpty()) {
				String baseRmk = paramMap.get("sjRmk");
				if (baseRmk == null) {
					baseRmk = "";
				}
				String histRmk = "[매뉴얼대상 Y→N 변경] 사유: " + verUpReason.trim() + " / 변경자: " + paramMap.get("userId");
				String sjRmk = baseRmk.isEmpty() ? histRmk : baseRmk + "\n" + histRmk;
				if (sjRmk.length() > 1000) {
					sjRmk = sjRmk.substring(0, 1000);
				}
				paramMap.put("sjRmk", sjRmk);
				wb21Mapper.updateSjRmk(paramMap);
			}
			wb22Svc.cleanupPlanExceptExcludedStages(
					paramMap.get("coCd"), paramMap.get("salesCd"), paramMap.get("planExcept"),
					paramMap.get("userId"), paramMap.get("pgmId"));
			syncSjVerUpTargets(paramMap);
			return fileTrgtKey;
		}else {
			return result;
		}
	}
	
	@Override
    public List<Map<String, String>> selectSjVerNoNext(Map<String, String> paramMap) {
  		return wb21Mapper.selectSjVerNoNext(paramMap);
    }
	
	//DATA DELETE
	@Override
	public int deleteSjNo(Map<String, String> paramMap) throws Exception {
		//---------------------------------------------------------------  
		//첨부 화일 권한체크  시작 -->삭제 권한 없으면 Exception, 관련 화일 전체 체크
	  	//   필수값 :  jobType, userId, comonCd
		//---------------------------------------------------------------  
        List<Map<String, String>> deleteFileList = cm08Svc.selectFileList(paramMap);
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

		//과제 삭제 처리
		int result = wb21Mapper.deleteSjNo(paramMap);

		//---------------------------------------------------------------  
		//첨부 화일 처리 시작  (처음 등록시에는 화일 삭제할게 없음)
		//---------------------------------------------------------------
        if (deleteFileList.size() > 0) {		  
		    for (Map<String, String> deleteDtl : deleteFileList) {
		    	String fileKey = deleteDtl.get("fileKey");
		        if (fileKey != null && !fileKey.isEmpty()) {	//경비내역이 있으면 처리함.
		        	cm08Svc.deleteFile( fileKey );
		        }
		    }
		}
        //---------------------------------------------------------------  
		//첨부 화일 처리  끝 
		//---------------------------------------------------------------  

		// 매뉴얼 삭제 시작
		String manualMc  = "";
		String manualElec = "";
		List<Map<String, String>> selectManualRows = wb21Mapper.selectManualRows(paramMap);
		if (selectManualRows.size() > 0) {		  
		    for (Map<String, String> deleteDtl : selectManualRows) {
				String trgt   = deleteDtl.getOrDefault("fileTrgtKey", "");
		    	String fileKey = deleteDtl.get("fileKey");

				// 매뉴얼별 fileKey 보관
				if (trgt.endsWith("-manualMc")) {
					manualMc = fileKey;
				} else if (trgt.endsWith("-manualElec")) {
					manualElec = fileKey;
				}
		        if (fileKey != null && !fileKey.isEmpty()) {	//매뉴얼이 있으면 처리함.
					//첨부파일 상세내역 연계자료 삭제 처리
				    cm08Svc.deleteFile( fileKey );
		        }
		    }
			paramMap.put("manualMc", manualMc);
			paramMap.put("manualElec", manualElec);
			wb21Mapper.deleteManualInfo(paramMap);
		}
		
		return result;
	}
	
	//Project 과제 체크
	@Override
	public Map<String, String> selectWbChk(Map<String, String> paramMap) {
		return wb21Mapper.selectWbChk(paramMap);
	}

	//외주 제작업체 수정
	@Override
	public int planMkerCdChange(Map<String, String> paramMap) {
		int result = wb21Mapper.planMkerCdChange(paramMap);
		return result;
	}

    // 과제등록,수정시에 매뉴얼 파일 등록하기 (삭제는 아래 deleteSalesCdManual 함수이용)
    // 파일 첨부하는 시점에 즉시 실행되며, 하나의 파일만 Upload 처리되게 구현됨
    // case1 최초 등록시 실행됨
    // case2 파일변경시 대체파일과 삭제대상 Key값이 manualFileDeleteArr에 전달됨(추후 감안 array로 처리함)
    @Override
    public int updateSalesCdManual(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
        Gson gson = new Gson();
        Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
        Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
        }.getType();
        int result = 0;
        // ---------------------------------------------------------------
        // 매뉴얼 파일 등록삭제는 권한 체크 없이 처리함
        // ---------------------------------------------------------------
        HashMap<String, String> param = new HashMap<>();
        param.put("userId", paramMap.get("userId"));
        param.put("coCd", paramMap.get("coCd"));
        param.put("comonCd", paramMap.get("comonCd")); // 프로트엔드에 넘어온 화일 저장 위치 정보

        String tripfileTrgtTyp = "WB2101P01";
        String manualType = paramMap.get("manualCall");
        // 세부내역별 키값에 대한부분은 작업일보 번호 + 경비인련번호로 구성함
        String tripfileTrgtKey = paramMap.get("fileTrgtKey") + "-" + manualType;
        String tempFileName = "";
        if (manualType.equals("manualMc")) {
            tempFileName = paramMap.get("manualMc");
        } else {
            tempFileName = paramMap.get("manualElec");
        }
        // 매뉴얼 첨부파일 처리
        try {
            paramMap.put("fileTrgtTyp", "WB2101P01");
            paramMap.put("fileTrgtKey", tripfileTrgtKey);
            cm08Svc.uploadFile(paramMap, mRequest);
        } catch (Exception e) {
            System.out.println(tempFileName + " 파일 삭제중 오류발생!!" + e.getMessage());
        }

        // Upload된 파일의 등록번호를 과제테이블에 반영하기
        // 매뉴얼은 최종본만 관리하는 것으로 설정함. salesCd별로 기계, 전기 매뉴얼 한개씩 관리하며,
        // 메뉴얼 이력을 관리하려면 테이블 구조를 바꿔야 함.
        if (manualType.equals("manualMc")) {
            paramMap.put("manualMc", paramMap.get("fileKey"));
        } else {
            paramMap.put("manualElec", paramMap.get("fileKey"));
        }
        result = wb21Mapper.updateSalesCdManual(paramMap);


        // ---------------------------------------------------------------
        // 이전 등록된 화일이 잇으면 삭제하기
        // ---------------------------------------------------------------
        List<Map<String, String>> deleteFileArr = gson.fromJson(paramMap.get("deleteFileArr"), stringList);
        if (deleteFileArr != null && deleteFileArr.size() > 0) {
            for (Map<String, String> dtlMap : deleteFileArr) {
                try {
                    cm08Svc.deleteFile(dtlMap.get("fileKey"));
                } catch (Exception e) {
                    System.out.println(dtlMap.get("fileName") + " 파일 등록중 오류발생!!" + e.getMessage());
                }
            }
        }

        // ---------------------------------------------------------------
        // 이전 등록된 화일이 잇으면 삭제하기 끝
        // ---------------------------------------------------------------

        return result;
    }

    // 과제등록,수정시에 매뉴얼 파일 삭제하기 (등록처리는 updateSalesCdManual 함수이용)
    @Override
    public int deleteSalesCdManual(Map<String, String> paramMap) throws Exception {

        String manualType = paramMap.get("manualCall");
        if (manualType.equals("manualMc")) {
            paramMap.put("manualMc", "");
        } else {
            paramMap.put("manualElec", "");
        }
        int result = wb21Mapper.updateSalesCdManual(paramMap);

        // 매뉴얼 파일 등록삭제는 권한 체크 없이 처리함
        Gson gson = new Gson();
        Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
        }.getType();
        List<Map<String, String>> deleteFileArr = gson.fromJson(paramMap.get("deleteFileArr"), stringList);
        if (deleteFileArr != null && deleteFileArr.size() > 0) {

            // ---------------------------------------------------------------
            // 첨부 화일 처리 시작
            // ---------------------------------------------------------------
            for (Map<String, String> dtlMap : deleteFileArr) {
                try {
                    cm08Svc.deleteFile(dtlMap.get("fileKey"));
                } catch (Exception e) {
                    System.out.println(dtlMap.get("fileName") + " 파일 삭제중 오류발생!!" + e.getMessage());
                }
            }
            // ---------------------------------------------------------------
            // 첨부 화일 처리 끝
            // ---------------------------------------------------------------
        }
        return result;
    }

	@Override
	public List<Map<String, String>> deDtChangChk(Map<String, String> paramMap) {
		return wb21Mapper.deDtChangChk(paramMap);
	}

	// 과제마감
	@Override
	public int endSjNo(Map<String, String> paramMap) throws Exception {
		Gson gson = new Gson();
		Type listType = new TypeToken<ArrayList<Map<String, String>>>(){}.getType();
		List<Map<String, String>> targetList = gson.fromJson(paramMap.get("targetList"), listType);
		
		int result = 0;
		for (Map<String, String> target : targetList) {
			Map<String, String> updateParam = new HashMap<>(paramMap);
			updateParam.putAll(target);
			result += wb21Mapper.endSjNo(updateParam);
		}
		return result;
	}

	@Override
	public List<Map<String, Object>> selectSameOrdrsSjList(Map<String, String> paramMap) {
		return wb21Mapper.selectSameOrdrsSjList(paramMap);
	}

	// ===== WB2101P01 동일 수주 내 타 설비(SALES_CD) 동시처리 =====
	// syncAction : UPDATE(과제수정), CONFIRM_Y(과제확정), CONFIRM_N(확정취소), VERUP(Ver.Up)
	private static final String[] SJ_SYNC_ROW_KEYS = {
		"coCd", "sjNo", "sjNm", "verNo", "salesCd", "mkerDiv", "mkerCd", "smrizeId", "beginDt", "deDt", "acptncDt",
		"reqreDaycnt", "dsgnDifCodeId", "dsgnPlanHour", "prdctnDifCodeId", "prdctnPlanHour", "sjRmk", "expectMh",
		"planExcept", "manualYn", "fileTrgtKey"
	};

	// 과제 수정 시 주 설비 입력값을 타 설비에 반영하는 항목 (과제명=설비명, 비고, 매뉴얼대상, 식별키는 각 설비 자기값 유지)
	private static final String[] SJ_SYNC_COPY_KEYS = {
		"mkerDiv", "mkerCd", "smrizeId", "beginDt", "deDt", "acptncDt", "reqreDaycnt",
		"dsgnDifCodeId", "dsgnPlanHour", "prdctnDifCodeId", "prdctnPlanHour", "expectMh", "planExcept"
	};

	private String toSafeStr(Object value) {
		return value == null ? "" : String.valueOf(value).trim();
	}

	private List<String> parseSyncSalesCdList(String syncSalesCdJson, String mainSalesCd) {
		List<String> result = new ArrayList<>();
		if (syncSalesCdJson == null || syncSalesCdJson.trim().isEmpty()) {
			return result;
		}
		Type listType = new TypeToken<ArrayList<String>>() {}.getType();
		List<String> rawList = new Gson().fromJson(syncSalesCdJson, listType);
		if (rawList == null) {
			return result;
		}
		for (String sc : rawList) {
			String trimmed = toSafeStr(sc);
			if (!trimmed.isEmpty() && !trimmed.equals(mainSalesCd) && !result.contains(trimmed)) {
				result.add(trimmed);
			}
		}
		return result;
	}

	private String[] resolveMainCoCdSalesCd(Map<String, String> paramMap) {
		String coCd = toSafeStr(paramMap.get("coCd"));
		String salesCd = toSafeStr(paramMap.get("salesCd"));
		if ((coCd.isEmpty() || salesCd.isEmpty()) && !toSafeStr(paramMap.get("fileTrgtKey")).isEmpty()) {
			Map<String, String> keyParam = new HashMap<>();
			keyParam.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
			Map<String, String> mainInfo = wb21Mapper.selectSjInfo(keyParam);
			if (mainInfo != null) {
				coCd = toSafeStr(((Map<String, ?>) mainInfo).get("coCd"));
				salesCd = toSafeStr(((Map<String, ?>) mainInfo).get("salesCd"));
			}
		}
		return new String[] { coCd, salesCd };
	}

	private List<Map<String, Object>> collectSyncTargets(Map<String, String> paramMap, String syncAction, StringBuilder errMsg) {
		List<Map<String, Object>> targets = new ArrayList<>();
		String[] main = resolveMainCoCdSalesCd(paramMap);
		List<String> salesCds = parseSyncSalesCdList(paramMap.get("syncSalesCdList"), main[1]);
		if (salesCds.isEmpty()) {
			return targets;
		}
		if (main[0].isEmpty() || main[1].isEmpty()) {
			errMsg.append("주 설비 정보를 확인할 수 없어 동시처리할 수 없습니다.");
			return targets;
		}
		String actionNm = "UPDATE".equals(syncAction) ? "동시 수정"
				: "CONFIRM_Y".equals(syncAction) ? "동시 확정"
				: "CONFIRM_N".equals(syncAction) ? "동시 확정취소" : "동시 Ver.Up";
		for (String targetSalesCd : salesCds) {
			Map<String, String> chkParam = new HashMap<>();
			chkParam.put("coCd", main[0]);
			chkParam.put("salesCd", main[1]);
			chkParam.put("targetSalesCd", targetSalesCd);
			List<Map<String, Object>> rows = wb21Mapper.selectSameOrdrsSjList(chkParam);
			if (rows == null || rows.isEmpty()) {
				errMsg.append("[" + targetSalesCd + "] 동일 수주 소속 설비가 아니므로 " + actionNm + "할 수 없습니다.");
				return targets;
			}
			Map<String, Object> row = rows.get(0);
			if (!"Y".equals(toSafeStr(row.get("sjExistYn"))) || toSafeStr(row.get("sjFileTrgtKey")).isEmpty()) {
				errMsg.append("[" + targetSalesCd + "] 등록된 과제가 없어 " + actionNm + "할 수 없습니다.");
				return targets;
			}
			if ("Y".equals(toSafeStr(row.get("sjEndYn")))) {
				errMsg.append("[" + targetSalesCd + "] 과제 마감된 설비이므로 " + actionNm + "할 수 없습니다.");
				return targets;
			}
			if ("Y".equals(toSafeStr(row.get("evlCloseYn")))) {
				errMsg.append("[" + targetSalesCd + "] 과제가 평가 완료되어 " + actionNm + "할 수 없습니다.");
				return targets;
			}
			boolean closed = "Y".equals(toSafeStr(row.get("sjCloseYn")));
			if (("UPDATE".equals(syncAction) || "CONFIRM_Y".equals(syncAction)) && closed) {
				errMsg.append("[" + targetSalesCd + "] 이미 확정된 과제이므로 " + actionNm + "할 수 없습니다.");
				return targets;
			}
			if (("CONFIRM_N".equals(syncAction) || "VERUP".equals(syncAction)) && !closed) {
				errMsg.append("[" + targetSalesCd + "] 미확정 과제이므로 " + actionNm + "할 수 없습니다.");
				return targets;
			}
			targets.add(row);
		}
		return targets;
	}

	// 컨트롤러에서 DB 변경 직전 호출하는 Final Pre-Check (오류 메시지 반환, 정상이면 null)
	@Override
	public String checkSjSyncTargets(Map<String, String> paramMap, String syncAction) {
		StringBuilder errMsg = new StringBuilder();
		collectSyncTargets(paramMap, syncAction, errMsg);
		return errMsg.length() > 0 ? errMsg.toString() : null;
	}

	private List<Map<String, Object>> requireSyncTargets(Map<String, String> paramMap, String syncAction) {
		StringBuilder errMsg = new StringBuilder();
		List<Map<String, Object>> targets = collectSyncTargets(paramMap, syncAction, errMsg);
		if (errMsg.length() > 0) {
			throw new IllegalStateException(errMsg.toString());
		}
		paramMap.put("syncCount", String.valueOf(targets.size()));
		return targets;
	}

	private Map<String, String> loadTargetSjRow(String targetFileTrgtKey, String targetSalesCd) {
		Map<String, String> keyParam = new HashMap<>();
		keyParam.put("fileTrgtKey", targetFileTrgtKey);
		Map<String, ?> info = wb21Mapper.selectSjInfo(keyParam);
		if (info == null) {
			throw new IllegalStateException("[" + targetSalesCd + "] 과제 정보를 찾을 수 없습니다.");
		}
		Map<String, String> row = new HashMap<>();
		for (String key : SJ_SYNC_ROW_KEYS) {
			row.put(key, info.get(key) == null ? "" : String.valueOf(info.get(key)));
		}
		return row;
	}

	private int syncSjUpdateTargets(Map<String, String> paramMap) throws Exception {
		List<Map<String, Object>> targets = requireSyncTargets(paramMap, "UPDATE");
		int result = 0;
		for (Map<String, Object> target : targets) {
			Map<String, String> row = loadTargetSjRow(toSafeStr(target.get("sjFileTrgtKey")), toSafeStr(target.get("salesCd")));
			for (String key : SJ_SYNC_COPY_KEYS) {
				row.put(key, toSafeStr(paramMap.get(key)));
			}
			row.put("userId", toSafeStr(paramMap.get("userId")));
			row.put("pgmId", toSafeStr(paramMap.get("pgmId")));
			result += wb21Mapper.sjUpdate(row);
			// 동시 수정 대상 설비도 일정예외사항(PLANEXCEPT01 외) 반영 시 제외 단계 일정/담당자/세부TASK 정리 (문제 등록 TASK 보존)
			wb22Svc.cleanupPlanExceptExcludedStages(
					row.get("coCd"), row.get("salesCd"), row.get("planExcept"),
					row.get("userId"), row.get("pgmId"));
		}
		return result;
	}

	private int syncSjConfirmYTargets(Map<String, String> paramMap) {
		List<Map<String, Object>> targets = requireSyncTargets(paramMap, "CONFIRM_Y");
		int result = 0;
		for (Map<String, Object> target : targets) {
			Map<String, String> row = loadTargetSjRow(toSafeStr(target.get("sjFileTrgtKey")), toSafeStr(target.get("salesCd")));
			row.put("userId", toSafeStr(paramMap.get("userId")));
			row.put("pgmId", toSafeStr(paramMap.get("pgmId")));
			result += wb21Mapper.sjConfirmY(row);
			result += wb21Mapper.sjCloseY(row);
		}
		return result;
	}

	private int syncSjConfirmNTargets(Map<String, String> paramMap) {
		List<Map<String, Object>> targets = requireSyncTargets(paramMap, "CONFIRM_N");
		int result = 0;
		for (Map<String, Object> target : targets) {
			Map<String, String> row = new HashMap<>();
			row.put("fileTrgtKey", toSafeStr(target.get("sjFileTrgtKey")));
			row.put("userId", toSafeStr(paramMap.get("userId")));
			row.put("pgmId", toSafeStr(paramMap.get("pgmId")));
			result += doSjConfirmN(row);
		}
		return result;
	}

	// Ver.Up : 설비별 자기 과제번호 기준 최신버전 + 1 로 신규 버전 생성 (주 설비 버전과 맞추지 않음)
	private int syncSjVerUpTargets(Map<String, String> paramMap) {
		List<Map<String, Object>> targets = requireSyncTargets(paramMap, "VERUP");
		int result = 0;
		for (Map<String, Object> target : targets) {
			String targetSalesCd = toSafeStr(target.get("salesCd"));
			String oldKey = toSafeStr(target.get("sjFileTrgtKey"));
			Map<String, String> row = loadTargetSjRow(oldKey, targetSalesCd);

			Map<String, String> verParam = new HashMap<>();
			verParam.put("coCd", row.get("coCd"));
			verParam.put("sjNo", row.get("sjNo"));
			verParam.put("salesCd", targetSalesCd);
			List<Map<String, String>> verList = wb21Mapper.selectSjVerNoNext(verParam);
			String newVerNo = (verList == null || verList.isEmpty()) ? "" : toSafeStr(((Map<String, ?>) verList.get(0)).get("verNo"));
			if (newVerNo.isEmpty()) {
				throw new IllegalStateException("[" + targetSalesCd + "] 다음 버전 정보를 확인할 수 없습니다.");
			}

			Map<String, String> closeParam = new HashMap<>();
			closeParam.put("fileTrgtKey", oldKey);
			closeParam.put("userId", toSafeStr(paramMap.get("userId")));
			closeParam.put("pgmId", toSafeStr(paramMap.get("pgmId")));
			doSjConfirmN(closeParam);

			int newKey = wb21Mapper.selectSjSeqNext(verParam);
			row.put("fileTrgtKey", Integer.toString(newKey));
			row.put("verNo", newVerNo);
			row.put("userId", toSafeStr(paramMap.get("userId")));
			row.put("pgmId", toSafeStr(paramMap.get("pgmId")));
			row.put("wb22Flag", toSafeStr(paramMap.get("wb22Flag")));
			int inserted = wb21Mapper.sjInsert(row);
			if (inserted == 0) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제 Ver.Up 등록에 실패했습니다.");
			}
			result += inserted;
		}
		return result;
	}
}
