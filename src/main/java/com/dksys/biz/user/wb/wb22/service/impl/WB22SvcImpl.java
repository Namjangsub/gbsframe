package com.dksys.biz.user.wb.wb22.service.impl;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.admin.cm.cm05.mapper.CM05Mapper;
import com.dksys.biz.admin.cm.cm05.service.CM05Svc;
import com.dksys.biz.admin.cm.cm08.service.CM08Svc;
import com.dksys.biz.admin.cm.cm15.service.CM15Svc;
import com.dksys.biz.rest.url.Base62Util;
import com.dksys.biz.rest.url.mapper.UrlMapper;
import com.dksys.biz.user.dw.dw02.mapper.DW02Mapper;
import com.dksys.biz.user.qm.qm01.mapper.QM01Mapper;
import com.dksys.biz.user.wb.wb21.mapper.WB21Mapper;
import com.dksys.biz.user.wb.wb22.mapper.WB22Mapper;
import com.dksys.biz.user.wb.wb22.service.WB22Svc;
import com.dksys.biz.util.ExceptionThrower;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

@Service
@Transactional(rollbackFor = Exception.class)
public class WB22SvcImpl implements WB22Svc {

	@Autowired
	WB22Mapper wb22Mapper;

	@Autowired
	WB22Svc wb22Svc;

	@Autowired
	CM08Svc cm08Svc;

	@Autowired
	CM15Svc cm15Svc;

	@Autowired
	QM01Mapper QM01Mapper;

	@Autowired
	DW02Mapper dw02Mapper;

	@Autowired
    WB21Mapper wb21Mapper;

	@Autowired
    CM05Mapper cm05Mapper;

	@Autowired
	CM05Svc cm05Svc;

	@Autowired
    private UrlMapper urlMapper;

	@Autowired
    private Base62Util base62Util;

	@Autowired
	ExceptionThrower thrower;

	@Override
	public int selectWbsSjListCount(Map<String, String> paramMap) {
		return wb22Mapper.selectWbsSjListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectWbsSjList(Map<String, String> paramMap) {
		return wb22Mapper.selectWbsSjList(paramMap);
	}

	@Override
	public Map<String, String> selectSjInfo(Map<String, String> paramMap) {
		return wb22Mapper.selectSjInfo(paramMap);
	}

	@Override
	public List<Map<String, String>> selectShipmentPhotoList(Map<String, String> paramMap, String fileTrgtTyp) {
		Map<String, String> param = new HashMap<String, String>(paramMap);
		param.put("fileTrgtTyp", fileTrgtTyp);
		return wb22Mapper.selectShipmentPhotoList(param);
	}

	@Override
	public int uploadShipmentPhoto(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		// CM08과 동일한 파일첨부 권한체크(CM15) 재사용 -->파일 업로드 권한 없으면 Exception 발생
		Map<String, String> authParam = new HashMap<String, String>();
		authParam.put("userId", paramMap.get("userId"));
		authParam.put("comonCd", paramMap.get("comonCd"));
		authParam.put("coCd", paramMap.get("coCd"));
		authParam.put("jobType", "fileUp");
		cm15Svc.selectFileAuthCheck(authParam);

		// CM08Svc.uploadFile은 salesCd/clntCd/prdtCd/prjctCd/ordrsNo를 그대로 저장해주므로
		// CM08 파일은 수정하지 않고 이 서비스 메서드만 그대로 재사용함
		Map<String, String> param = new HashMap<String, String>();
		param.put("userId", paramMap.get("userId"));
		param.put("comonCd", paramMap.get("comonCd"));
		param.put("coCd", paramMap.get("coCd"));
		param.put("fileTrgtTyp", paramMap.get("pgmId"));
		param.put("fileTrgtKey", paramMap.get("fileTrgtKey"));
		param.put("salesCd", paramMap.get("salesCd"));
		param.put("clntCd", paramMap.get("clntCd"));
		param.put("prdtCd", paramMap.get("prdtCd"));
		param.put("prjctCd", paramMap.get("prjctCd"));
		param.put("ordrsNo", paramMap.get("ordrsNo"));
		param.put("itemCd", paramMap.get("itemCd"));

		return cm08Svc.uploadFile(param, mRequest);
	}

	@Override
	public List<Map<String, String>> selectWBS1Level(Map<String, String> paramMap) {
		return wb22Mapper.selectWBS1Level(paramMap);
	}

	@Override
	public int wbsLevel1Insert(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {

		HashMap<String, String> param = new HashMap<>();
		param.put("coCd", paramMap.get("coCd"));
		param.put("year", paramMap.get("year"));
		param.put("ordrsNo", paramMap.get("salesCd").substring(0, 5));
		// 해당하는 수주번호에 과제확정이면서 일정이 미확정인애들 + TARGET(C/U)
		List<Map<String, String>> salesCdList = wb22Mapper.salesCdList(param);

		int result = 0;
		Gson gson = new Gson();
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		List<Map<String, String>> level1Snapshot = new ArrayList<>();
		if (sharngArr != null) {
			for (Map<String, String> row : sharngArr) {
				level1Snapshot.add(new HashMap<>(row));
			}
		}
		String mainCoCd = toSafeStr(paramMap.get("coCd"));
		String mainSalesCd = toSafeStr(paramMap.get("salesCd"));
		String mainPlanExcept = resolvePlanExcept(mainCoCd, mainSalesCd, paramMap.get("planExcept"));
		boolean mainPlanExceptActive = isPlanExceptActive(mainPlanExcept);

		if (sharngArr != null && sharngArr.size() > 0) {
			int i = 0;
			for (Map<String, String> sharngMap : sharngArr) {
				String wbsPlansDt = sharngMap.get("wbsPlansDt");
				String wbsPlaneDt = sharngMap.get("wbsPlaneDt");
				String daycnt = sharngMap.get("daycnt");
				String creatId = sharngMap.get("creatId");
				String creatPgm = sharngMap.get("creatPgm");
				String stageCodeId = toSafeStr(sharngMap.get("wbsPlanCodeId"));
				sharngMap.put("coCd", paramMap.get("coCd"));

				boolean isPlanExceptLockedStage = mainPlanExceptActive && isPlanExceptExcludedCode(mainPlanExcept, stageCodeId);

				if (!sharngMap.containsKey("fileTrgtKey")) {
					if (isPlanExceptLockedStage) {
						clearLevel1MapFields(sharngMap);
					}
					String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(paramMap);
					sharngMap.put("wbsPlanNo", wbsPlanNo);

					String fileTrgtKey = wb22Mapper.selectWbsSeqNext(paramMap);
					sharngMap.put("fileTrgtKey", fileTrgtKey);

					sharngMap.put("seq", String.valueOf(i + 1));

					result += wb22Mapper.wbsLevel1Insert(sharngMap);
				} else {
					sharngMap.put("wbsPlanCodeKind", stageCodeId);
					String chkValue = toSafeStr(sharngMap.get("wbsPlanMngId"));
					boolean shouldClearStage = isPlanExceptLockedStage || chkValue.isEmpty();
					if (shouldClearStage) {
						// 문제(TB_WB24M02) 등록된 TASK는 삭제/초기화 제외, 미등록 TASK 및 1레벨 일정·담당자만 정리
						StageCleanupResult cleanup = cleanupStageLevel2RespectingIssues(
								mainCoCd, mainSalesCd, stageCodeId,
								toSafeStr(creatId).isEmpty() ? toSafeStr(paramMap.get("userId")) : toSafeStr(creatId),
								toSafeStr(creatPgm).isEmpty() ? "WB2201M01" : toSafeStr(creatPgm));
						result += cleanup.deletedCount;
						if (!cleanup.hasIssue) {
							if (isPlanExceptLockedStage) {
								clearLevel1MapFields(sharngMap);
							}
							result += wb22Mapper.wbsLevel1Update(sharngMap);
						}
					} else {
						result += wb22Mapper.wbsLevel1Update(sharngMap);
						// level1 담당자로 TASK 담당자 일괄 수정
						result += wb22Mapper.wbsLevel2MngIdUpdate(sharngMap);
						// 실적이 있으면 실적테이블의 id도 수정
						result += wb22Mapper.wbsRsltsMngIdUpdate(sharngMap);
					}
				}
				i++;
				// 프로젝트 전체일경우
				if ("Y".equals(sharngMap.get("allPjtYn"))) {
					for (Map<String, String> salesRow : salesCdList) {
						String salesCd = salesRow.get("salesCd");
						String target  = salesRow.get("target");					// 등록대상 : C , 수정대상 : U
						String closeYn = salesRow.get("closeYn");					// 계획확정 여부
						String wb22VerNo = salesRow.get("wb22VerNo");					// 계획확정 여부
						if ("N".equals(closeYn) && !salesCd.equals(sharngMap.get("salesCd"))) {	// 미확정일정이면서 salesCd가 다를경우에 대한 insert or update 작업
							// salesCd 기준으로 반복이므로, 여기서 salesCd 세팅
							sharngMap.put("salesCd", salesCd);
							sharngMap.put("ordrsNo", salesRow.get("ordrsNo"));

							if ("C".equals(target) && !paramMap.get("salesCd").equals(salesCd)) {	// 아직 일정이 생성안된경우 각 salesCd를 돌면서 insert 처음 들어온 salesCd는 제외 (위에서 이미 insert 작업했음)
								String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(param);
								sharngMap.put("wbsPlanNo", wbsPlanNo);

								String fileTrgtKey = wb22Mapper.selectWbsSeqNext(param);
								sharngMap.put("fileTrgtKey", fileTrgtKey);

								sharngMap.put("seq", String.valueOf(i + 1));
								// 신규 버전은 1로 시작
								sharngMap.put("verNo", "1");
								sharngMap.put("creatId",  paramMap.get("userId"));
								sharngMap.put("creatPgm", paramMap.get("pgmId"));

								result += wb22Mapper.wbsLevel1Insert(sharngMap);
							} else if ("U".equals(target)) { // UPDATE 대상
								Map<String, String> updateTargetRow = wb22Mapper.selectWbsPlanTarget(sharngMap);
								if (updateTargetRow != null && !updateTargetRow.isEmpty()) {
									sharngMap.put("fileTrgtKey", updateTargetRow.get("fileTrgtKey"));
									result += wb22Mapper.wbsLevel1Update(sharngMap);
								} else {
									String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(param);
									sharngMap.put("wbsPlanNo", wbsPlanNo);

									String fileTrgtKey = wb22Mapper.selectWbsSeqNext(param);
									sharngMap.put("fileTrgtKey", fileTrgtKey);

									sharngMap.put("seq", String.valueOf(i + 1));
									sharngMap.put("verNo", wb22VerNo);
									sharngMap.put("creatId",  paramMap.get("userId"));
									sharngMap.put("creatPgm", paramMap.get("pgmId"));

									result += wb22Mapper.wbsLevel1Insert(sharngMap);
								}
							} else {
								throw new RuntimeException("생성오류!! 전산실에 문의해주세요.");
							}
						}
					}
				}
				// Task계획 포함일경우
				if ("Y".equals(sharngMap.get("taskPlanYn"))) {
					Map<String, String> copyParam = new HashMap<>();
					copyParam.put("coCd", paramMap.get("coCd"));
					copyParam.put("salesCd", paramMap.get("salesCd"));
					copyParam.put("wbsPlanCodeKind", sharngMap.get("wbsPlanCodeId"));  // ★ Level2 쿼리는 부모 Level1 의 codeId 기준
					List<Map<String, String>> copyWBS2Level = wb22Mapper.selectWBS2Level(copyParam);

					// 복사 원본이 없으면 패스
					if (copyWBS2Level == null || copyWBS2Level.isEmpty()) {
						continue;
					}

					// 여기서 부터 수정하면됨 잘보거라!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!! 
					for (Map<String, String> salesRow : salesCdList) {
						String wbsPlanCodeId    = sharngMap.get("wbsPlanCodeId");
						String coCd         = sharngMap.get("coCd");
						String salesCd      = salesRow.get("salesCd"); 	
						String closeYn 		= salesRow.get("closeYn");					// 계획확정 여부
						//  && !salesCd.equals(paramMap.get("salesCd"))
						if ("N".equals(closeYn)) {
							Map<String, String> param2 = new HashMap<>();
							param2.put("coCd", coCd);
							param2.put("salesCd", salesCd);
							param2.put("wbsPlanCodeKind", wbsPlanCodeId);  // ★ Level2 쿼리는 부모 Level1 의 codeId 기준
							List<Map<String, String>> selectWBS2Level = wb22Mapper.selectWBS2Level(param2);
							if (selectWBS2Level != null && selectWBS2Level.size() > 0) {
								for (Map<String, String> level2Map : selectWBS2Level) {
									HashMap<String, String> taskParam = new HashMap<>(level2Map);
									taskParam.put("wbsPlansDt", wbsPlansDt);
									taskParam.put("wbsPlaneDt", wbsPlaneDt);
									taskParam.put("daycnt", daycnt);
									taskParam.put("creatId", creatId);
									taskParam.put("creatPgm", creatPgm);
									wb22Mapper.wbsLevel2Update(taskParam);
								}
							} else{
								// task새롭게 insert 작업
								int k = 0;
								for (Map<String, String> tempMap : copyWBS2Level) {
									HashMap<String, String> taskParam = new HashMap<>();
									String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(paramMap);
									String newFileTrgtKey = wb22Mapper.selectWbsSeqNext(paramMap);
									taskParam.put("fileTrgtKey", newFileTrgtKey);
									taskParam.put("coCd", paramMap.get("coCd"));
									taskParam.put("wbsPlanNo", wbsPlanNo);
									taskParam.put("wbsPlanCodeKind", sharngMap.get("wbsPlanCodeId"));
									taskParam.put("wbsPlanCodeNm", tempMap.get("wbsPlanCodeNm"));
									taskParam.put("salesCd", salesCd);
									taskParam.put("verNo", "1");  // 신규 버전은 1로 시작
									taskParam.put("wbsPlanMngId", sharngMap.get("wbsPlanMngId"));
									taskParam.put("wbsPlansDt", sharngMap.get("wbsPlansDt"));
									taskParam.put("wbsPlaneDt", sharngMap.get("wbsPlaneDt"));
									taskParam.put("daycnt", sharngMap.get("daycnt"));
									taskParam.put("wbsPlanStsCodeId", sharngMap.get("wbsPlanStsCodeId"));

									int wbsPlanCodeId2 = wb22Mapper.selectMaxWbsCode(sharngMap);
									String codeId = "";
									if (wbsPlanCodeId2 < 10) {
										codeId = "0" + String.valueOf(wbsPlanCodeId2);
									} else {
										codeId = String.valueOf(wbsPlanCodeId2);
									}
									taskParam.put("wbsPlanCodeId", sharngMap.get("wbsPlanCodeId") + codeId);
									taskParam.put("creatId", paramMap.get("userId"));
									taskParam.put("creatPgm", paramMap.get("pgmId"));
									taskParam.put("seq", String.valueOf(k + 1));

									result = wb22Mapper.wbsLevel2Insert(taskParam);
									k++;
								}
							}
						}
					}
				}
				// 실적삭제할 경우
				if ("Y".equals(sharngMap.get("rsltDete"))) {

					 // 1) 실적이 있는 SALES_CD 목록 조회 (wbsRsltsChkExist 재사용)
					Map<String, String> rsltParam = new HashMap<>();
					rsltParam.put("coCd", paramMap.get("coCd"));
					rsltParam.put("ordrsNo", paramMap.get("salesCd").substring(0, 5));
					rsltParam.put("wbsPlanCodeKind", sharngMap.get("wbsPlanCodeId"));
					List<Map<String, String>> rsltExistList = wb22Mapper.wbsRsltsChkExist(rsltParam);
					// SALES_CD만 Set으로 뽑기
					Set<String> rsltSalesCdSet = new HashSet<>();
					for (Map<String, String> row : rsltExistList) {
						rsltSalesCdSet.add(row.get("salesCd"));
					}

					for (Map<String, String> salesRow : salesCdList) {
						String wbsPlanCodeId    = sharngMap.get("wbsPlanCodeId");
						String coCd         = sharngMap.get("coCd");
						String salesCd      = salesRow.get("salesCd"); 	
						String closeYn 		= salesRow.get("closeYn");		// 계획확정 여부
						String wb22VerNo 	= salesRow.get("wb22VerNo");	// 계획버전

						// 계획 확정(Y)이면 건드리면 안되니 기존대로 필터링
						if (!"N".equals(closeYn)) {
							continue;
						}

						// 실적 없는 SALES_CD는 스킵
						if (!rsltSalesCdSet.contains(salesCd)) {
							continue;
						}

						Map<String, String> param3 = new HashMap<>();
						param3.put("coCd", coCd);
						param3.put("salesCd", salesRow.get("salesCd"));
						param3.put("wbsPlanCodeKind", wbsPlanCodeId);
						List<Map<String, String>> targetWBS2Level = wb22Mapper.selectWBS2Level(param3);
						for (Map<String, String> trgRow : targetWBS2Level) {
							if (trgRow.get("rsltsFileTrgtKey") != null) {
								wb22Mapper.wbsRsltsDelete(trgRow);	// task 실적삭제

								//---------------------------------------------------------------
								//첨부 화일 처리 권한체크 시작 -->파일 업로드, 삭제 권한 없으면 Exception 처리 됨
								//   필수값 :  jobType, userId, comonCd
								//---------------------------------------------------------------
								HashMap<String, String> fileParam = new HashMap<>();
								fileParam.put("userId", paramMap.get("userId"));
								HashMap<String, String> authParam = new HashMap<>();
								authParam.putAll(paramMap);
								authParam.put("fileTrgtTyp", "WB2201P02");

								// selectTrgtWbsRsltList 에서 FILE_TRGT_KEY 하나씩 꺼내서 처리
								String fileTrgtKey = trgRow.get("rsltsFileTrgtKey");
								if (fileTrgtKey == null || fileTrgtKey.isEmpty()) {
									continue;
								}
								
								// 현재 타겟키 세팅
								authParam.put("fileTrgtKey", fileTrgtKey);

								// 해당 fileTrgtKey 에 매핑된 파일 전체 조회
								List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(authParam);

								// 권한체크 + 삭제
								for (Map<String, String> deleteFile : deleteFileList) {
									// 삭제할 파일 하나씩 점검 필요(전체 목록에서 삭제 선택시 필요함)
									// 접근 권한 없으면 Exception 발생
									fileParam.put("comonCd", deleteFile.get("comonCd"));  //삭제할 파일이 보관된 저장 위치 정보
									fileParam.put("coCd", authParam.get("coCd"));
									fileParam.put("jobType", "fileDelete");
									cm15Svc.selectFileAuthCheck(fileParam);

									//---------------------------------------------------------------
									// 첨부 화일 처리  실제 삭제
									//---------------------------------------------------------------
									cm08Svc.deleteFile(deleteFile.get("fileKey"));
								}
								//---------------------------------------------------------------
								//첨부 화일 처리  끝
								//---------------------------------------------------------------
							}
							wb22Mapper.wbsLevel2Delete(trgRow);	// task 계획삭제
						}
						// task새롭게 insert 작업
						HashMap<String, String> insertMap = new HashMap<>();
						insertMap.put("userId", paramMap.get("userId"));
						insertMap.put("wbsPlanCodeId", wbsPlanCodeId);
						List<Map<String, String>> selectWbsTaskTempletList = wb22Mapper.selectWbsTaskTempletList(insertMap);
						if (selectWbsTaskTempletList != null && selectWbsTaskTempletList.size() > 0) {
							int k = 0;
							for (Map<String, String> tempMap : selectWbsTaskTempletList) {
								HashMap<String, String> taskParam2 = new HashMap<>();
								String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(paramMap);
								String newFileTrgtKey = wb22Mapper.selectWbsSeqNext(paramMap);
								taskParam2.put("fileTrgtKey", newFileTrgtKey);
								taskParam2.put("coCd", paramMap.get("coCd"));
								taskParam2.put("wbsPlanNo", wbsPlanNo);
								taskParam2.put("wbsPlanCodeKind", sharngMap.get("wbsPlanCodeId"));
								taskParam2.put("wbsPlanCodeNm", tempMap.get("codeNm"));
								taskParam2.put("salesCd", salesCd);
								taskParam2.put("verNo", wb22VerNo);
								taskParam2.put("wbsPlanMngId", sharngMap.get("wbsPlanMngId"));
								taskParam2.put("wbsPlansDt", sharngMap.get("wbsPlansDt"));
								taskParam2.put("wbsPlaneDt", sharngMap.get("wbsPlaneDt"));
								taskParam2.put("daycnt", sharngMap.get("daycnt"));
								taskParam2.put("wbsPlanStsCodeId", sharngMap.get("wbsPlanStsCodeId"));
								taskParam2.put("creatId", paramMap.get("userId"));
								taskParam2.put("creatPgm", "WB2201P01");
								taskParam2.put("verUpReason", sharngMap.get("verUpReason"));

								int wbsPlanCodeId3 = wb22Mapper.selectMaxWbsCode(sharngMap);
								String codeId = "";
								if (wbsPlanCodeId3 < 10) {
									codeId = "0" + String.valueOf(wbsPlanCodeId3);
								} else {
									codeId = String.valueOf(wbsPlanCodeId3);
								}
								taskParam2.put("wbsPlanCodeId", sharngMap.get("wbsPlanCodeId") + codeId);
								taskParam2.put("seq", String.valueOf(k + 1));
								
								result = wb22Mapper.wbsLevel2Insert(taskParam2);
							}
							k++;
						}
						
					}
				}
			}
		}
		// 동일 수주 내 체크된 타 설비(SALES_CD) 1레벨 일정계획 동시 수립 (단일 트랜잭션 + Final Pre-Check)
		result += syncLevel1PlanToTargets(paramMap, level1Snapshot);
		return result;
	}

	@Override
	public int wbsLevel1Update(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		int result = 0;
		Gson gson = new Gson();
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0) {
			for (Map<String, String> sharngMap : sharngArr) {
				result = wb22Mapper.wbsLevel1Update(sharngMap);
			}
		}
		return result;
	}

	@Override
	public List<Map<String, String>> selectWBS2Level(Map<String, String> paramMap) {
		return wb22Mapper.selectWBS2Level(paramMap);
	}

	@Override
	public int wbsLevel2Insert(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gson = new Gson();

		int result = 0;

		// Task 계획 저장시 해당 과제가 확정(Y)이면서 Task등록하는 일정이있어야하며 해당 일정도 Y인지 Check
		int wbsLevel2InsertChk = wb22Mapper.wbsLevel2InsertChk(paramMap);
		if (wbsLevel2InsertChk == 0) {
			throw new RuntimeException("Task 계획을 저장할 수 없습니다. 일정확인 후 다시 시도해주세요.");
		}

		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

		List<Map<String, String>> deletArr = gson.fromJson(paramMap.get("deleteRowArr"), stringList);
		if (deletArr != null && deletArr.size() > 0) {
			for (Map<String, String> sharngMap : deletArr) {
				
			}
		}

		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0) {
			int i = 0;
			for (Map<String, String> sharngMap : sharngArr) {
				// System.out.println(sharngMap.get("fileTrgtKey"));
				if (sharngMap.get("fileTrgtKey").length() > 0) {
					sharngMap.put("seq", String.valueOf(i + 1));
					result = wb22Mapper.wbsLevel2Update(sharngMap);
				} else {
					sharngMap.put("coCd", paramMap.get("coCd"));
					String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(paramMap);
					sharngMap.put("wbsPlanNo", wbsPlanNo);
					sharngMap.put("wbsPlanCodeKind", paramMap.get("wbsPlanCodeKind"));
					int wbsPlanCodeId = wb22Mapper.selectMaxWbsCode(paramMap);

					String codeId = "";
					if (wbsPlanCodeId < 10) {
						codeId = "0" + String.valueOf(wbsPlanCodeId);
					} else {
						codeId = String.valueOf(wbsPlanCodeId);
					}
					sharngMap.put("wbsPlanCodeId", paramMap.get("wbsPlanCodeKind") + codeId);

					sharngMap.put("seq", String.valueOf(i + 1));
					String fileTrgtKey = wb22Mapper.selectWbsSeqNext(paramMap);
					sharngMap.put("fileTrgtKey", fileTrgtKey);
					result = wb22Mapper.wbsLevel2Insert(sharngMap);
				}
				i++;
			}
		}

		Type stringList1 = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> deleteRowArr = gson.fromJson(paramMap.get("deleteRowArr"), stringList1);
		if (deleteRowArr != null && deleteRowArr.size() > 0) {
			for (Map<String, String> sharngMap : deleteRowArr) {
				// 실적먼저 지워져야함
				wb22Mapper.wbsRsltsDelete(sharngMap);
				result = wb22Mapper.wbsLevel2Delete(sharngMap);
			}
		}
		// 해당 계획에 대한 모든 실적과 Task 계획이 삭제되었으면 도면관리 대장에도 삭제
		int wbsRsltsLevel2Count = wb22Mapper.selectWbsRsltsLevel2Count(paramMap);
		if (wbsRsltsLevel2Count ==  0 && "WBSCODE03".equals(paramMap.get("wbsPlanCodeKind"))) {
			paramMap.put("dwgNo", paramMap.get("salesCd"));
			result += dw02Mapper.deleteDrawDocItem(paramMap);
		}

		// 동일 수주 내 체크된 타 설비(SALES_CD) 2레벨 TASK 계획 동시 수립/삭제 (단일 트랜잭션 + Final Pre-Check)
		result += syncLevel2TasksToTargets(paramMap, sharngArr, deleteRowArr);

		return result;
	}

	@Override
	public int wbsVerUpInsert(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		// Ver.up Check : 해당 버전에 ClOSE_YN이 Y인지 체크
		List<Map<String, String>> chkList = wb22Mapper.wbsVerUpInsertChk(paramMap);

		// 조회 결과가 없으면 이미 CLOSE_YN이 'N'인 상태이므로 실행 중지
		if (chkList == null || chkList.isEmpty()) {
			return 0;
		}

		int result = 0;
		Gson gson = new Gson();
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0) {
			int i = 0;
			for (Map<String, String> sharngMap : sharngArr) {
				sharngMap.put("seq", String.valueOf(i + 1));
				wb22Mapper.wbsVerUpInsert(sharngMap);
				result++;
				i++;
			}
			wb22Mapper.wbsVerUpUpdate(paramMap);
			// 동일 수주 내 체크된 타 설비(SALES_CD) 1레벨 일정계획 동시 Ver.Up (단일 트랜잭션 + Final Pre-Check)
			result += syncWbsVerUpToTargets(paramMap, sharngArr);
		}
		return result;
	}

	@Override
	public List<Map<String, String>> selectVerNoNext(Map<String, String> paramMap) {
		return wb22Mapper.selectVerNoNext(paramMap);
	}

	@Override
	public int wbsLevel1confirm(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		int result = 0;
		Gson gson = new Gson();
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		boolean syncOnlyTargets = "Y".equals(paramMap.get("syncOnlyTargets"));
		if (!syncOnlyTargets) {
			if (sharngArr != null && sharngArr.size() > 0) {
				for (Map<String, String> sharngMap : sharngArr) {
					result = wb22Mapper.wbsLevel1confirm(sharngMap);
					result += wb22Mapper.wbsLevel1confirmAll(sharngMap); // 전체 Y 설정
					sharngMap.put("wbsPlanCodeKind", sharngMap.get("wbsPlanCodeId"));
					String chkValue = toSafeStr(sharngMap.get("wbsPlanMngId"));
					if (chkValue.isEmpty()) {
						// level1 담당자와 일정이 없으면 문제 미등록 TASK만 안전하게 삭제 처리
						StageCleanupResult cleanup = cleanupStageLevel2RespectingIssues(
								toSafeStr(sharngMap.get("coCd")).isEmpty() ? toSafeStr(paramMap.get("coCd")) : toSafeStr(sharngMap.get("coCd")),
								toSafeStr(sharngMap.get("salesCd")).isEmpty() ? toSafeStr(paramMap.get("salesCd")) : toSafeStr(sharngMap.get("salesCd")),
								toSafeStr(sharngMap.get("wbsPlanCodeId")),
								toSafeStr(sharngMap.get("creatId")).isEmpty() ? toSafeStr(paramMap.get("userId")) : toSafeStr(sharngMap.get("creatId")),
								toSafeStr(sharngMap.get("creatPgm")).isEmpty() ? "WB2201M01" : toSafeStr(sharngMap.get("creatPgm")));
						result += cleanup.deletedCount;
					} else {
						// level1 담당자로 TASK 담당자 일괄 수정
						result += wb22Mapper.wbsLevel2MngIdUpdate(sharngMap);
					}
				}
			}
		} else if (sharngArr != null && sharngArr.size() > 0) {
			// 주 설비가 이미 확정된 상태에서 체크된 미확정 타 설비에 현재 1레벨 일정을 먼저 반영 후 일괄 확정
			result += syncLevel1PlanToTargets(paramMap, sharngArr);
		}
		// 동일 수주 내 체크된 타 설비(SALES_CD) 1레벨 일정계획 동시 확정 (단일 트랜잭션 + Final Pre-Check)
		result += syncLevel1ConfirmToTargets(paramMap, sharngArr);
		return result;
	}

	@Override
	public int wbsLevel2confirm(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		int result = 0;
		Gson gson = new Gson();
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0) {
			for (Map<String, String> sharngMap : sharngArr) {
				result += wb22Mapper.wbsLevel2confirm(sharngMap);
			}
		}
		return result;
	}

	@Override
	public List<Map<String, String>> selectRsltsSharngList(Map<String, String> paramMap) {
		return wb22Mapper.selectRsltsSharngList(paramMap);
	}

	@Override
	public List<Map<String, String>> selectRsltsApprovalList(Map<String, String> paramMap) {
		return wb22Mapper.selectRsltsApprovalList(paramMap);
	}

	@Override
	public int wbsRsltsInsert(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		// DB 변경 직전 Final Pre-Check (주 대상 + 동시 등록/미완료 수정 대상)
		Map<String, Object> mainPreCheck = checkMainRsltsPreCondition(paramMap, true);
		List<Map<String, String>> preparedSyncTargets = validateAndPrepareSyncTargets(paramMap, mainPreCheck, true);

		int fileTrgtKey = wb22Mapper.selectWbsRstlsSeqNext(paramMap);
		paramMap.put("rsltsFileTrgtKey", Integer.toString(fileTrgtKey));

		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		int result = wb22Mapper.wbsRsltsInsert(paramMap);

		// WBS Task실적 등록시 해당 Task의 WBS_PLAN_CODE_KIND가 'WBSCODE03'(설계완료)이고 실적등록하는 SALES_CD가 도면관리 대장에 없으면 자동 등록처리
		int wbsPlanCodeKindCount = wb22Mapper.selectWbsPlanCodeKindCount(paramMap);
		if (wbsPlanCodeKindCount == 1 && "WBSCODE03".equals(paramMap.get("wbsPlanCodeKind2_P"))) {

			Map<String, String> salesCdMap = new HashMap<>();
			salesCdMap.put("salesCd", paramMap.get("salesCd2_P"));
			Map<String, Object> selectDrawDocItemInfo = dw02Mapper.selectDrawDocItemInfo(salesCdMap);

			Map<String, String> paramMap2 = new HashMap<>();
			paramMap2.put("prdtGrp", (String) selectDrawDocItemInfo.get("prdtGrp"));
			paramMap2.put("equipNm", (String) selectDrawDocItemInfo.get("equipNm"));
			paramMap2.put("clntCd",  (String) selectDrawDocItemInfo.get("clntCd"));
			paramMap2.put("clntNm",  (String) selectDrawDocItemInfo.get("clntNm"));

			paramMap2.put("dwgNo", paramMap.get("salesCd2_P"));
			paramMap2.put("salesCd", paramMap.get("salesCd2_P"));
			paramMap2.put("dsgnEmpNm", paramMap.get("userNm"));
			paramMap2.put("startDt", paramMap.get("wbsRsltssDt"));
			paramMap2.put("remark", paramMap.get("wbsRsltsCnts"));
			paramMap2.put("userId", paramMap.get("userId"));
			paramMap2.put("pgmId", paramMap.get("pgmId"));

			result += dw02Mapper.insertDrawItem(paramMap2);
		}

		Gson gson = new Gson();

		// String pgParam1 = "{\"actionType\":\""+ "T" +"\",";
		// pgParam1 += "\"fileTrgtKey\":\""+ fileTrgtKey +"\",";
		// pgParam1 += "\"coCd\":\""+ paramMap.get("coCd") +"\",";
		// pgParam1 += "\"lvl\":\""+ paramMap.get("lvl") +"\",";
		// pgParam1 += "\"idx\":\""+ paramMap.get("idx") +"\",";
		// pgParam1 += "\"salesCd\":\""+ paramMap.get("salesCd") +"\",";
		// pgParam1 += "\"ordrsNo\":\""+ paramMap.get("ordrsNo") +"\",";
		// pgParam1 += "\"codeKind\":\""+ paramMap.get("codeKind") +"\",";
		// pgParam1 += "\"codeId\":\""+ paramMap.get("codeId") +"\"}";

		String pgParam = "{\"fileTrgtKey\":\"" + fileTrgtKey + "\"}";

//		String todoTitle1 = paramMap.get("clntNm_P") + "-" + paramMap.get("clntPjtNm_P") + "(" + paramMap.get("salesCd2_P") + ") " + paramMap.get("wbsPlanCodeNm2_P") + " 실적 공유";
//		String todoTitle1 = paramMap.get("clntNm_P") + "-" + paramMap.get("clntPjtNm_P") + paramMap.get("salesCd2_P") + " 실적 공유";
		String todoTitle1 = "[WBS실적_등록]" + paramMap.get("salesCd2_P") + paramMap.get("wbsPlanCodeNm2_P");

		// String todoTitle = "TASK명 : " + paramMap.get("wbsPlanCodeNm2_P") + ", SALES CODE : " + paramMap.get("salesCd2_P") + " 실적일자 : " +
		// paramMap.get("wbsRsltssDt") + " ~ " + paramMap.get("wbsRsltseDt");

		Type stringList2 = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowSharngListArr"), stringList2);
		if (sharngArr != null && sharngArr.size() > 0) {
			int i = 0;
			for (Map<String, String> sharngMap : sharngArr) {
				sharngMap.put("reqNo", paramMap.get("wbsRsltsNo"));
				sharngMap.put("fileTrgtKey", paramMap.get("rsltsFileTrgtKey"));
				sharngMap.put("pgmId", paramMap.get("pgmId"));
				sharngMap.put("userId", paramMap.get("userId"));
				sharngMap.put("sanCtnSn", Integer.toString(i + 1));
				sharngMap.put("pgParam", pgParam);
				sharngMap.put("todoTitle", todoTitle1);
				QM01Mapper.insertWbsSharngList(sharngMap);
				i++;
			}
		}

//		String todoTitle2 = paramMap.get("clntNm_P") + "-" + paramMap.get("clntPjtNm_P") + "(" + paramMap.get("salesCd2_P") + ") " + paramMap.get("wbsPlanCodeNm2_P") + " 실적 결재";
//		String todoTitle2 = paramMap.get("clntNm_P") + "-" + paramMap.get("clntPjtNm_P") + paramMap.get("salesCd2_P") + " 실적 결재";
		String todoTitle2 = "[WBS실적_등록]" + paramMap.get("salesCd2_P") + paramMap.get("wbsPlanCodeNm2_P");

		// 결재
		Type stringList3 = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> approvalArr = gson.fromJson(paramMap.get("rowApprovalListArr"), stringList3);
		if (approvalArr != null && approvalArr.size() > 0) {
			int i = 0;
			for (Map<String, String> approvalMap : approvalArr) {
//	            try {
				approvalMap.put("reqNo", paramMap.get("wbsRsltsNo"));
				approvalMap.put("fileTrgtKey", paramMap.get("rsltsFileTrgtKey"));
				approvalMap.put("pgmId", paramMap.get("pgmId"));
				approvalMap.put("userId", paramMap.get("userId"));
				approvalMap.put("sanCtnSn", Integer.toString(i + 1));
				approvalMap.put("pgParam", pgParam);
				approvalMap.put("todoTitle", todoTitle2);
				QM01Mapper.insertWbsApprovalList(approvalMap);
				i++;
//	            } catch (Exception e) {
//	                System.out.println("error2"+e.getMessage());
//	            }
			}
		}

		// ---------------------------------------------------------------
		// 첨부 화일 처리 권한체크 시작 -->파일 업로드, 삭제 권한 없으면 Exception 처리 됨
		// 필수값 : jobType, userId, comonCd
		// ---------------------------------------------------------------
		List<Map<String, String>> uploadFileList = gsonDtl.fromJson(paramMap.get("uploadFileArr"), dtlMap);
		if (uploadFileList.size() > 0) {
			// 접근 권한 없으면 Exception 발생
			paramMap.put("jobType", "fileUp");
			cm15Svc.selectFileAuthCheck(paramMap);
		}
		// ---------------------------------------------------------------
		// 첨부 화일 권한체크 끝
		// ---------------------------------------------------------------
		// ---------------------------------------------------------------
		// 첨부 화일 처리 시작 (처음 등록시에는 화일 삭제할게 없음)
		// ---------------------------------------------------------------
		if (uploadFileList.size() > 0) {
			paramMap.put("fileTrgtTyp", paramMap.get("pgmId"));
			paramMap.put("fileTrgtKey", paramMap.get("rsltsFileTrgtKey"));
			cm08Svc.uploadFile(paramMap, mRequest);
		}
		// ---------------------------------------------------------------
		// 첨부 화일 처리 끝
		// ---------------------------------------------------------------

		// 동일 수주 내 체크된 타 설비(SALES_CD) 동시 실적 등록 (단일 트랜잭션, 공유/결재·첨부파일은 주 대상 전용)
		if (!preparedSyncTargets.isEmpty()) {
			result += processSyncTargetRslts(paramMap, preparedSyncTargets);
		} else {
			paramMap.put("syncCount", "0");
			paramMap.put("syncInsertCount", "0");
			paramMap.put("syncUpdateCount", "0");
		}

		return result;
	}

	@Override
	public int wbsRsltsUpdate(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		// DB 변경 직전 Final Pre-Check (주 대상 + 동시 수정/등록 대상)
		Map<String, Object> mainPreCheck = checkMainRsltsPreCondition(paramMap, false);
		List<Map<String, String>> preparedSyncTargets = validateAndPrepareSyncTargets(paramMap, mainPreCheck, true);

		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		// ---------------------------------------------------------------
		// 첨부 화일 처리 권한체크 시작 -->파일 업로드, 삭제 권한 없으면 Exception 처리 됨
		// 필수값 : jobType, userId, comonCd
		// ---------------------------------------------------------------
		HashMap<String, String> param = new HashMap<>();
		param.put("userId", paramMap.get("userId"));
		param.put("coCd", paramMap.get("coCd"));
		param.put("comonCd", paramMap.get("comonCd")); // 프로트엔드에 넘어온 화일 저장 위치 정보

		List<Map<String, String>> uploadFileList = gsonDtl.fromJson(paramMap.get("uploadFileArr"), dtlMap);
		if (uploadFileList.size() > 0) {
			// 접근 권한 없으면 Exception 발생 (jobType, userId, comonCd 3개 필수값 필요)
			param.put("jobType", "fileUp");
			cm15Svc.selectFileAuthCheck(param);
		}
		String[] deleteFileArr = gsonDtl.fromJson(paramMap.get("deleteFileArr"), String[].class);
		List<String> deleteFileList = Arrays.asList(deleteFileArr);
		for (String fileKey : deleteFileList) { // 삭제할 파일 하나씩 점검 필요(전체 목록에서 삭제 선택시 필요함)
			Map<String, String> fileInfo = cm08Svc.selectFileInfo(fileKey);
			// 접근 권한 없으면 Exception 발생
			param.put("comonCd", fileInfo.get("comonCd")); // 삭제할 파일이 보관된 저장 위치 정보
			param.put("jobType", "fileDelete");
			cm15Svc.selectFileAuthCheck(param);
		}
		// ---------------------------------------------------------------
		// 첨부 화일 권한체크 끝
		// ---------------------------------------------------------------

		int result = wb22Mapper.wbsRsltsUpdate(paramMap);
		Gson gson = new Gson();

		String pgParam = "{\"fileTrgtKey\":\"" + paramMap.get("rsltsFileTrgtKey") + "\"}";

//		String todoTitle1 = paramMap.get("clntNm_P") + "-" + paramMap.get("clntPjtNm_P") + "(" + paramMap.get("salesCd2_P") + ") " + paramMap.get("wbsPlanCodeNm2_P") + " 실적 공유";
//		String todoTitle1 = paramMap.get("clntNm_P") + "-" + paramMap.get("clntPjtNm_P") + paramMap.get("salesCd2_P") + " 실적 공유";
		String todoTitle1 = "[WBS실적_변경]" + paramMap.get("salesCd2_P") + paramMap.get("wbsPlanCodeNm2_P");

		paramMap.put("reqNo", paramMap.get("wbsRsltsNo"));
		paramMap.put("salesCd", paramMap.get("salesCd2_P"));

		QM01Mapper.deleteWbsSharngList(paramMap);
		if (Integer.parseInt(paramMap.get("approvalYnCnt")) == 0) {
//			QM01Mapper.deleteWbsSharngList(paramMap);

			Type stringList2 = new TypeToken<ArrayList<Map<String, String>>>() {
			}.getType();
			List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowSharngListArr"), stringList2);
			if (sharngArr != null && sharngArr.size() > 0) {
				int i = 0;
				for (Map<String, String> sharngMap : sharngArr) {
					try {
						sharngMap.put("reqNo", paramMap.get("wbsRsltsNo"));
						sharngMap.put("fileTrgtKey", paramMap.get("rsltsFileTrgtKey"));
						sharngMap.put("pgmId", paramMap.get("pgmId"));
						sharngMap.put("userId", paramMap.get("userId"));
						sharngMap.put("sanCtnSn", Integer.toString(i + 1));
						sharngMap.put("pgParam", pgParam);
						sharngMap.put("todoTitle", todoTitle1);
						QM01Mapper.insertWbsSharngList(sharngMap);
						i++;
					} catch (Exception e) {
						System.out.println("error2" + e.getMessage());
					}
				}
			}

//			String todoTitle2 = paramMap.get("clntNm_P") + "-" + paramMap.get("clntPjtNm_P") + "(" + paramMap.get("salesCd2_P") + ") " + paramMap.get("wbsPlanCodeNm2_P") + " 실적 결재";
			String todoTitle2 = "[WBS실적_변경]" + paramMap.get("salesCd2_P") + paramMap.get("wbsPlanCodeNm2_P");

			// 결재
			Type stringList3 = new TypeToken<ArrayList<Map<String, String>>>() {
			}.getType();
			List<Map<String, String>> approvalArr = gson.fromJson(paramMap.get("rowApprovalListArr"), stringList3);
			if (approvalArr != null && approvalArr.size() > 0) {
				int i = 0;
				for (Map<String, String> approvalMap : approvalArr) {
					try {
						approvalMap.put("reqNo", paramMap.get("wbsRsltsNo"));
						approvalMap.put("fileTrgtKey", paramMap.get("rsltsFileTrgtKey"));
						approvalMap.put("pgmId", paramMap.get("pgmId"));
						approvalMap.put("userId", paramMap.get("userId"));
						approvalMap.put("sanCtnSn", Integer.toString(i + 1));
						approvalMap.put("pgParam", pgParam);
						approvalMap.put("todoTitle", todoTitle2);
						QM01Mapper.insertWbsApprovalList(approvalMap);
						i++;
					} catch (Exception e) {
						System.out.println("error2" + e.getMessage());
					}
				}
			}

		}

		// List<Map<String, String>> sharngChk = QM01Mapper.deleteWbsSharngListChk(paramMap);
		// if (sharngChk.size() == 0) {
		// QM01Mapper.deleteWbsSharngList(paramMap);
		// }

		// List<Map<String, String>> approvalgChk = QM01Mapper.deleteWbsApprovalListChk(paramMap);
		// if (approvalgChk.size() > 0) {
		// QM01Mapper.deleteWbsApprovalList(paramMap);
		// }

		// ---------------------------------------------------------------
		// 첨부 화일 처리 시작
		// ---------------------------------------------------------------
		if (uploadFileList.size() > 0) {
			paramMap.put("fileTrgtTyp", paramMap.get("pgmId"));
			paramMap.put("fileTrgtKey", paramMap.get("rsltsFileTrgtKey"));
			cm08Svc.uploadFile(paramMap, mRequest);
		}

		for (String fileKey : deleteFileList) {
			cm08Svc.deleteFile(fileKey);
		}
		// ---------------------------------------------------------------
		// 첨부 화일 처리 끝
		// ---------------------------------------------------------------

		// 수정 시 체크된 동일 수주 내 타 설비(SALES_CD) 동시 실적 수정(기등록 미확정) 및 신규 등록(미등록)
		if (!preparedSyncTargets.isEmpty()) {
			result += processSyncTargetRslts(paramMap, preparedSyncTargets);
		} else {
			paramMap.put("syncCount", "0");
			paramMap.put("syncInsertCount", "0");
			paramMap.put("syncUpdateCount", "0");
		}

		return result;
	}

	@Override
	public int wbsRsltsconfirm(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		int result = 0;
		result = wb22Mapper.wbsRsltsconfirm(paramMap);
		if ("WBSCODE03".equals(paramMap.get("wbsPlanCodeKind"))){
			// 설계만 처리되어야함.  WBSCODE03
			// 설계완료 확정인경우
			if ( "Y".equals(paramMap.get("flag"))) {
				// 실적 확정시 모든 실적 확정 상태이면 해당 과제의 REL_DT 업데이트 처리
				int closeYnChk = wb22Mapper.wbsRsltsCloseChk(paramMap);
				if (closeYnChk == 1) {
					// 설계도면 관리 대장 출도일자 설정하기
					result += dw02Mapper.updateRelDtNew(paramMap);
					
					// === h4ng10, sms 에게 공유 TO-DO / 알림톡 추가 ===
					String salesCd = paramMap.get("salesCd");
					String todoTitle = "[설계 완료 공유] " + (salesCd != null ? salesCd : "");
					// 설계완료시 공유대상자 조회 (USE_YN='Y' 활성 사용자만 필터링)
					List<Map<String, String>> selectChildCodeList = cm05Svc.selectChildCodeList(paramMap);
					String[] targetUsers = new String[0];
					if (selectChildCodeList != null && !selectChildCodeList.isEmpty()) {
						String codeEtc = selectChildCodeList.get(0).get("codeEtc");
						if (codeEtc != null && !codeEtc.trim().isEmpty()) {
							targetUsers = codeEtc.split("\\s*,\\s*");
						}
					}
					for (int i = 0; i < targetUsers.length; i++) {
						if (targetUsers[i] == null || targetUsers[i].trim().isEmpty()) {
							continue;
						}
						Map<String, String> sharngMap = new HashMap<>();
						sharngMap.put("coCd", paramMap.get("coCd"));
						// pgParam
						String pgParam = String.format("{\"coCd\":\"%s\",\"salesCd\":\"%s\",\"planVerNo\":\"%s\",\"histYn\":\"N\"}",
							paramMap.get("coCd"), salesCd, paramMap.get("wbsPlanVerNo"));
						sharngMap.put("reqNo", paramMap.get("wbsRsltsNo")); // 실적번호
						sharngMap.put("fileTrgtKey", paramMap.get("rsltsFileTrgtKey")); //
						sharngMap.put("pgmId", "WB2201P01");
						sharngMap.put("userId", paramMap.get("userId"));
						sharngMap.put("sanCtnSn", Integer.toString(i + 1));
						sharngMap.put("pgParam", pgParam);
						sharngMap.put("todoTitle", todoTitle);
						sharngMap.put("todoDiv1CodeId", "TODODIV10");
						sharngMap.put("todoDiv2CodeId", "TODODIV1015");
						sharngMap.put("usrNm", targetUsers[i]); // TODO_ID
						sharngMap.put("salesCd", salesCd);
						sharngMap.put("pgPath", "/user/wb/wb22/WB2201P01.html");
						
						sharngMap.put("todoCoCd", paramMap.get("coCd"));
						sharngMap.put("histNo", "");
						
						try {
							QM01Mapper.insertWbsSharngList(sharngMap);
						} catch (Exception e) {}
					}
					paramMap.put("isDesignComplete", "Y");
				}
			} else {
				wb22Mapper.deleteDesignShare(paramMap);
				
				// 설계도면 관리 대장 출도일자 지우기
				result += dw02Mapper.updateRelDtInit(paramMap);
			}
		}
		// 동일 수주 내 체크된 타 설비(SALES_CD) TASK 실적확정/확정취소 일괄 처리 (단일 트랜잭션 + Final Pre-Check)
		result += syncRsltsConfirmToTargets(paramMap);
		return result;
	}

	@Override
	public List<Map<String, String>> selectTodoRsltsView(Map<String, String> paramMap) {
		return wb22Mapper.selectTodoRsltsView(paramMap);
	}

	@Override
	public List<Map<String, String>> selectIncompleteJob(Map<String, String> paramMap) {
		return wb22Mapper.selectIncompleteJob(paramMap);
	}

	@Override
	public void callCopyWbsPlan(Map<String, String> paramMap) {
		wb22Mapper.callCopyWbsPlan(paramMap);
	}

	@Override
	public int selectWbsTaskTempletCount(Map<String, String> paramMap) {
		return wb22Mapper.selectWbsTaskTempletCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectWbsTaskTempletList(Map<String, String> paramMap) {
		return wb22Mapper.selectWbsTaskTempletList(paramMap);
	}

	@Override
	public int saveWbsTaskTempletList(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) {
		int result = 0;
		Gson gson = new Gson();
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		List<Map<String, String>> delArr = gson.fromJson(paramMap.get("taskDeleteRowArr"), stringList);
		if (delArr != null && delArr.size() > 0) {
			for (Map<String, String> sharngMap : delArr) {
				result = wb22Mapper.wbsTaskTempletDelete(sharngMap);
			}
		}

		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0) {
			for (Map<String, String> sharngMap : sharngArr) {
				// 상위 코드
				sharngMap.put("codeKind", paramMap.get("wbsPlanCodeId"));
				// codeId 값이 없으면 insert
				if (sharngMap.get("codeId").isEmpty()) {
					String wbsPlanNo = wb22Mapper.selectNewWbsTaskTempletCd(sharngMap);
					sharngMap.put("codeId", wbsPlanNo);

					result = wb22Mapper.wbsTaskTempletInsert(sharngMap);
				} else {
					result = wb22Mapper.wbsTaskTempletUpdate(sharngMap);
				}

			}
		}

		return result;
	}

	// 유저별 템플릿 serviceImplement
	// ------------------------------------------------------------------------------------------------------
	@Override
	public int selectWbsUserTaskTempletCount(Map<String, String> paramMap) {
		return wb22Mapper.selectWbsUserTaskTempletCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectWbsUserTaskTempletList(Map<String, String> paramMap) {
		return wb22Mapper.selectWbsUserTaskTempletList(paramMap);
	}

	@Override
	public int saveWbsUserTaskTempletList(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) {
		int result = 0;
		Gson gson = new Gson();
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		result = wb22Mapper.wbsUserTaskTempletDelete(paramMap);

		result = 0;
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0) {
			for (Map<String, String> sharngMap : sharngArr) {
				// 상위 코드
				sharngMap.put("codeKind", paramMap.get("codeKind"));
				sharngMap.put("codeDesc", paramMap.get("codeDesc"));
				sharngMap.put("userId", paramMap.get("userId"));
				// codeId 값이 없으면 insert
				if (sharngMap.get("codeId").isEmpty()) {
					result = wb22Mapper.wbsUserTaskTempletInsert(sharngMap);
				} else {
					result = wb22Mapper.wbsUserTaskTempletUpdate(sharngMap);
				}

			}
		}

		return result;
	}

	// ------------------------------------------------------------------------------------------------------

	@Override
	public List<Map<String, String>> selectHistWBS1Level(Map<String, String> paramMap) {
		return wb22Mapper.selectHistWBS1Level(paramMap);
	}

	// 계획일괄복사부분
	@Override
	public int ModalwbsPlanconfirmListCount(Map<String, String> paramMap) {
		return wb22Mapper.ModalwbsPlanconfirmListCount(paramMap);
	}

	// 전체 계획일정복사 부분
	@Override
	public List<Map<String, String>> ModalwbsPlanconfirmList(Map<String, String> paramMap) {
		return wb22Mapper.ModalwbsPlanconfirmList(paramMap);
	}

	@Override
	public int ModalwbsPlanListCount(Map<String, String> paramMap) {
		return wb22Mapper.ModalwbsPlanListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> ModalwbsPlanList(Map<String, String> paramMap) {
		return wb22Mapper.ModalwbsPlanList(paramMap);
	}

	@Override
	public int confirm_copy(Map<String, String> paramMap) {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		HashMap<String, String> param = new HashMap<>();
		param.put("userId", paramMap.get("userId"));

		// 데이터처리 시작
		int result = 0;

		List<Map<String, String>> dtlParam = gsonDtl.fromJson(paramMap.get("rowList"), dtlMap);

		String userId = "";
		String sYear = "";
		userId = paramMap.get("userId");
		sYear = paramMap.get("year");
		String sameTimeFlag = paramMap.get("sameTimeFlag");
		String sourceFileTrgtKey = paramMap.get("fileTrgtKey");

		if (dtlParam.size() > 0) {

			for (Map<String, String> dtl : dtlParam) {

				String dtaChk = dtl.get("dtaChk").toString();
				String planCloseYn = dtl.get("planCloseYn");
				dtl.put("creatId", userId);
				dtl.put("year", sYear);

				if ("U".equals(dtaChk)) {

					// 확정(Y) 상태인 경우 일정/과제 버전업 선행 처리
					if ("Y".equals(planCloseYn)) {
						// 1. 일정(Schedule) 버전업
						Map<String, String> verUpParam = new HashMap<>();
						verUpParam.put("coCd", dtl.get("coCd"));
						verUpParam.put("salesCd", dtl.get("salesCd"));
						verUpParam.put("verNo", dtl.get("planVerNo"));
						verUpParam.put("verUpReason", "[" + paramMap.get("salesCd") + "] 일정 복사");
						List<Map<String, String>> chkList = wb22Mapper.wbsVerUpInsertChk(verUpParam);
						if (chkList != null && chkList.size() > 0) {
							String oldVerNo = chkList.get(0).get("verNo");
							int newVerNo = Integer.parseInt(oldVerNo) + 1;
							verUpParam.put("verNo", oldVerNo);
							verUpParam.put("newVerNo", String.valueOf(newVerNo));

							for (Map<String, String> chkMap : chkList) {
								chkMap.put("creatId", userId);
								chkMap.put("verUpReasonb", verUpParam.get("verUpReason"));
								wb22Mapper.wbsVerUpInsert(chkMap);
							}
							wb22Mapper.wbsVerUpUpdate(verUpParam);
						}
					}

					// 2. 통합 복사 (과제도 함께 복사하는 경우)
					if ("Y".equals(sameTimeFlag)) {
						Map<String, String> copyDtl = new HashMap<>(dtl);
						copyDtl.put("fileTrgtKey", sourceFileTrgtKey); // 복사할 원본 과제의 fileTrgtKey
						copyDtl.put("userId", userId);
						copyDtl.put("pgmId", "WB2101M02"); // 과제관리 화면 PGM ID

						if ("Y".equals(planCloseYn)) {
							// 대상이 확정 상태면 삭제 없이 버전(targetVerNo)을 올려서 Insert (과제 버전업)
							String oldProjectVerNo = copyDtl.get("verNo");
							int newProjectVerNo = (oldProjectVerNo != null && !oldProjectVerNo.isEmpty()) ? Integer.parseInt(oldProjectVerNo) + 1 : 2;
							copyDtl.put("targetSjNo", copyDtl.get("sjNo"));
							copyDtl.put("targetVerNo", String.valueOf(newProjectVerNo));
							copyDtl.put("targetCloseYn", "Y"); // 복사된 과제도 확정 상태로 설정
							wb21Mapper.copy_wb21(copyDtl);
							wb21Mapper.insertWb21Hist(copyDtl);
						} else {
							// 대상이 미확정 상태면 기존 과제 삭제 후 동일 버전 유지
							copyDtl.put("targetSjNo", copyDtl.get("sjNo"));
							copyDtl.put("targetVerNo", copyDtl.get("verNo"));
							copyDtl.put("targetCloseYn", "N");
							wb21Mapper.delete_wb21(copyDtl);
							wb21Mapper.copy_wb21(copyDtl);
						}
					}

					List<Map<String, String>> chkCount = wb22Mapper.selectWbcPlan(dtl);

					if (chkCount.size() == 0) {
						// insert
						List<Map<String, String>> chkList = wb22Mapper.selectWbcPlan(paramMap);

						for (Map<String, String> chkMap : chkList) {

							dtl.put("wbsPlanCodeId", chkMap.get("wbsPlanCodeId"));
							dtl.put("verNo", "1");
							dtl.put("sortNo", chkMap.get("seq"));
							dtl.put("wbsPlanMngId", chkMap.get("wbsPlanMngId"));
							dtl.put("wbsPlansDt", chkMap.get("wbsPlansDt"));
							dtl.put("wbsPlaneDt", chkMap.get("wbsPlaneDt"));
							dtl.put("daycnt", chkMap.get("daycnt"));
							dtl.put("wbsPlanStsCodeId", chkMap.get("wbsPlanStsCodeId"));
							dtl.put("creatPgm", chkMap.get("creatPgm"));

							String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(dtl);
							dtl.put("wbsPlanNo", wbsPlanNo);

							String fileTrgtKey = wb22Mapper.selectWbsSeqNext(dtl);
							dtl.put("fileTrgtKey", fileTrgtKey);

							result = wb22Mapper.wbsLevel1Insert(dtl);
						}
					} else {
						// update
						List<Map<String, String>> chkList = wb22Mapper.selectWbcPlan(paramMap);

						if (chkList.size() == 0) { // 데이터가 없을시 대상데이터를 null 셋팅한다.
							dtl.put("wbsPlanCodeId", "");
							dtl.put("wbsPlanMngId", "");
							dtl.put("wbsPlansDt", "");
							dtl.put("wbsPlaneDt", "");
							dtl.put("daycnt", "");
							dtl.put("wbsPlanStsCodeId", "");
							dtl.put("creatPgm", "WB2201M01");

							result = wb22Mapper.updateWbcPlan(dtl);
						} else {
							for (Map<String, String> chkMap : chkList) {

								dtl.put("wbsPlanCodeId", chkMap.get("wbsPlanCodeId"));
								dtl.put("wbsPlanMngId", chkMap.get("wbsPlanMngId"));
								dtl.put("wbsPlansDt", chkMap.get("wbsPlansDt"));
								dtl.put("wbsPlaneDt", chkMap.get("wbsPlaneDt"));
								dtl.put("daycnt", chkMap.get("daycnt"));
								dtl.put("wbsPlanStsCodeId", chkMap.get("wbsPlanStsCodeId"));
								dtl.put("creatPgm", chkMap.get("creatPgm"));

								result = wb22Mapper.updateWbcPlan(dtl);
							}
						}
					}

				}
			}

		}
		// 데이터 처리 끝
		return result;
	}

	@Override
	public List<Map<String, String>> selectWbcPlanTodoList(Map<String, String> paramMap) {
		return wb22Mapper.selectWbcPlanTodoList(paramMap);
	}

	@Override
	public int wbcPlanTodoInsert(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();

		int result = 0;

		Gson gson = new Gson();

		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowSharngListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0) {
			int i = 0;
			for (Map<String, String> sharngMap : sharngArr) {
				String pgParam = "{\"coCd\":\"" + sharngMap.get("coCd") + "\",";
				pgParam += "\"salesCd\":\"" + sharngMap.get("salesCd") + "\",";
				pgParam += "\"planVerNo\":\"" + sharngMap.get("verNo") + "\",";
				pgParam += "\"histYn\":\"" + sharngMap.get("histYn") + "\"";
				if ("WB2101P01".equals(sharngMap.get("pgmId"))) {
					pgParam += ",\"fileTrgtKey\":\"" + sharngMap.get("fileTrgtKey") + "\"";
				}
				pgParam += "}";
				sharngMap.put("sanCtnSn", Integer.toString(i + 1));
				sharngMap.put("pgParam", pgParam);
				result = QM01Mapper.insertWbsSharngList(sharngMap);
				i++;
			}
		}
		return result;
	}

	// 일괄확정부분
	@Override
	public int Modalwb22noconfirmListCount(Map<String, String> paramMap) {
		return wb22Mapper.Modalwb22noconfirmListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> Modalwb22noconfirmList(Map<String, String> paramMap) {
		return wb22Mapper.Modalwb22noconfirmList(paramMap);
	}

	// 일괄확정
	@Override
	public int confirm_wb22(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		HashMap<String, String> param = new HashMap<>();
		param.put("userId", paramMap.get("userId"));
		param.put("comonCd", paramMap.get("comonCd")); // 프로트엔드에 넘어온 화일 저장 위치 정보

		// 데이터처리 시작
		int result = 0;

		// 상세수정
		List<Map<String, String>> dtlParam = gsonDtl.fromJson(paramMap.get("detailArr"), dtlMap);
		for (Map<String, String> dtl : dtlParam) {
			// 반복문에서는 각 맵(dtl)에 "userId"와 "pgmId"를 추가
			// dtl.put("userId", paramMap.get("userId"));
			// dtl.put("pgmId", paramMap.get("pgmId"));

			String dataChk = dtl.get("dataChk").toString();
			// "dataChk" 값을 확인하여 "I"인 경우 세부정보를 삽입
			if ("U".equals(dataChk)) {
				// 데이터 처리
				result = wb22Mapper.confirm_wb22(dtl);
			}
		}
		// 데이터 처리 끝
		return result;
	}
	// 일괄확정부분 끝

	@Override
	public List<Map<String, String>> selectWbcPlanUpdteTodoList(Map<String, String> paramMap) {
		return wb22Mapper.selectWbcPlanUpdteTodoList(paramMap);
	}

	@Override
	public Map<String, String> wbsResultLastVerNoSearch(Map<String, String> paramMap) {
		return wb22Mapper.wbsResultLastVerNoSearch(paramMap);
	}

	// wbs계획 관리 변경사항 저장
	@Override
	public int updateWbsChanges(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		int result = 0;
		
		// Gson을 사용하여 JSON 데이터를 파싱
		Gson gson = new Gson();
		Type listType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

		// JSON 형식의 "changedData" 추출
		List<Map<String, String>> changedDataList = gson.fromJson(paramMap.get("changedData"), listType);

		// 데이터 존재 시 주 설비의 각 변경 단계에 일정계획(시작일/종료일) 존재 여부 사전 검증 후 저장
		if (changedDataList != null && !changedDataList.isEmpty()) {
			String coCd = toSafeStr(paramMap.get("coCd"));
			String salesCd = toSafeStr(paramMap.get("salesCd"));
			for (Map<String, String> changedData : changedDataList) {
				changedData.put("coCd", coCd);
				changedData.put("salesCd", salesCd);
				if (changedData.get("chgReason") == null) {
					changedData.put("chgReason", "");
				}
				String wbsPlanCodeId = toSafeStr(changedData.get("wbsPlanCodeId"));
				if (!wbsPlanCodeId.isEmpty()) {
					Map<String, String> findParam = new HashMap<>();
					findParam.put("coCd", coCd);
					findParam.put("salesCd", salesCd);
					findParam.put("wbsPlanCodeId", wbsPlanCodeId);
					Map<String, ?> existing = wb22Mapper.selectWbsPlanTarget(findParam);
					if (!hasValidStageSchedule(existing)) {
						throw new IllegalStateException("일정계획이 없는 단계에는 변경사유를 저장할 수 없습니다.");
					}
				}
			}
			for (Map<String, String> changedData : changedDataList) {
				result += wb22Mapper.updateWbsChanges(changedData);
			}
			// 동일 수주 내 체크된 타 설비(SALES_CD) 변경사유 동시 저장 (단일 트랜잭션 + Final Pre-Check)
			result += syncWbsChangesToTargets(paramMap, changedDataList);
		}
		
		return result;
	}

	@Override
	public Map<String, String> generateShortUrl(Map<String, String> paramMap) {

		String longUrl = paramMap.get("longUrl");
        String strId = urlMapper.getUrlIdByLongUrl(longUrl);
        int id = 0;
        if (strId == null || strId.equals("")) {
        	String chkCode = "QRGeration"; // 비밀코드는 고정 문자열 -> DB에 저장용도임
//        	Map<String, String> paramMap = new HashMap<>();
        	paramMap.put("longUrl", longUrl);
            paramMap.put("chkCode", chkCode);
            id = urlMapper.insertLongUrl(paramMap);

        	Object paramValue = paramMap.get("id");
        	if (paramValue != null && paramValue instanceof Integer) {
        		id = ((Integer) paramValue).intValue();
        	}

        	if (id > 0) {
//        		id = Integer.parseInt(paramMap.get("id"));
        	} else {
        		throw new IllegalArgumentException("등록중 오류가 발생 했습니다.");
        	}
        	
        } else {
        	id = Integer.parseInt(strId);
        }
        String shortUrl = base62Util.encoding(id);

    	Map<String, String> returnMap = new HashMap<>();
    	returnMap.put("shortUrl", paramMap.get("hostAddress") + "/s/" + shortUrl);
    	returnMap.put("chkCode", urlMapper.getChkCodeById(id));
    	
        return returnMap;
	}
	


	@Override
	public int wbsLevel1GantUpdate(Map<String, String> paramMap) {
		return wb22Mapper.wbsLevel1GantUpdate(paramMap);
	}
	
	@Override
	public int wbsLevel2GantInsert(Map<String, String> paramMap) {
		String fileTrgtKey = wb22Mapper.selectWbsSeqNext(paramMap);
		paramMap.put("fileTrgtKey", fileTrgtKey);

		String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(paramMap);
		paramMap.put("wbsPlanNo", wbsPlanNo);
		
		int wbsPlanCodeId = wb22Mapper.selectMaxWbsCode(paramMap);

		String codeId = "";
		if (wbsPlanCodeId < 10) {
			codeId = "0" + String.valueOf(wbsPlanCodeId);
		} else {
			codeId = String.valueOf(wbsPlanCodeId);
		}
		paramMap.put("wbsPlanCodeId", paramMap.get("wbsPlanCodeKind") + codeId);
		
		return wb22Mapper.wbsLevel2Insert(paramMap);
	}
	
	@Override
	public int wbsRsltsGantInsert(Map<String, String> paramMap) {
		int fileTrgtKey = wb22Mapper.selectWbsRstlsSeqNext(paramMap);
		paramMap.put("rsltsFileTrgtKey", Integer.toString(fileTrgtKey));

		return wb22Mapper.wbsRsltsInsert(paramMap);
	}
	
	//간트에서 일정 삭제 요청 처리
	@Override
	public int wbsRsltsGantDelete(Map<String, String> paramMap) {
		String cat = paramMap.get("cat");
		if (cat == null || cat.equals("PLAN")) {
			if (wb22Mapper.wbsRsltsGantDeleteChk(paramMap) > 0 ) {	// 실적자료가 존재하면 삭제 불가능
				return 0;
			} else {
				return wb22Mapper.wbsLevel2Delete(paramMap);	// 담당자 계획 삭제
			}
		} else if (cat == null || cat.equals("DO")) {
			return wb22Mapper.wbsRsltsGantDelete(paramMap);		// 담당자 실적 삭제
		} else {
			return 0;
		}
	}

	@Override
	public int updateWbsPlan(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		// 미확정 필터링 로직 제거: 확정/미확정 상관없이 버전업 처리
		// List<Map<String, String>> chkList = wb22Mapper.wbsVerUpInsertChk(paramMap);
		// 조회 결과가 없으면 이미 CLOSE_YN이 'N'인 상태이므로 실행 중지 -> 미확정으로 들어온 경우 방지
		// if (chkList == null || chkList.isEmpty()) {
		// 	return 0;
		// }

		int wbsIssueExistChk = wb22Mapper.wbsIssueExistChk(paramMap);
		if (wbsIssueExistChk > 0 && "delete".equals(paramMap.get("changeType"))) {
			throw new RuntimeException("이미 문제가 등록되어 있어 삭제할 수 없습니다.");
		}

		int result = 0;

		Gson gson = new Gson();
		Type stringList = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> sharngArr = gson.fromJson(paramMap.get("rowListArr"), stringList);
		if (sharngArr != null && sharngArr.size() > 0) {
			int i = 0;
			// 최초 일정 변경시 insert 작업
			for (Map<String, String> sharngMap : sharngArr) {
				if (!sharngMap.containsKey("fileTrgtKey")) {
					String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(paramMap);
					sharngMap.put("wbsPlanNo", wbsPlanNo);

					String fileTrgtKey = wb22Mapper.selectWbsSeqNext(paramMap);
					sharngMap.put("fileTrgtKey", fileTrgtKey);

					sharngMap.put("seq", String.valueOf(i + 1));
					sharngMap.put("verNo", "1");

					result += wb22Mapper.wbsLevel1Insert(sharngMap);
				} 
				// else {
				// 	sharngMap.put("seq", String.valueOf(i + 1));
				// 	wb22Mapper.wbsVerUpInsert(sharngMap);		// Histoty Insert
				// }
				result++;
				i++;
			}
			// wb22Mapper.wbsVerUpUpdate(paramMap);	// verNo Update
			// if (paramMap.get("flag") != null && "Y".equals(paramMap.get("flag"))) {
			// 	wb22Mapper.wbsLevel1confirmAll(paramMap); // 전체 Y 설정
			// }
		}

		// 내용삭제만 실적 및 파일삭제처리
		String changeType = paramMap.get("changeType");
		if ("delete".equals(changeType)) {
			// 일정 WBS실적 변경
			HashMap<String, String> dtlMap = new HashMap<>();
			dtlMap.put("coCd", paramMap.get("coCd"));
			dtlMap.put("salesCd", paramMap.get("salesCd"));
			dtlMap.put("wbsPlanCodeId", paramMap.get("wbsPlanCodeId"));
			dtlMap.put("wbsPlanMngId", "");
			dtlMap.put("wbsPlansDt", "");
			dtlMap.put("wbsPlaneDt", "");
			dtlMap.put("daycnt", "0");
			dtlMap.put("wbsPlanStsCodeId", "WBSPLANSTS10");
			dtlMap.put("creatId", paramMap.get("creatId"));
			dtlMap.put("creatPgm", paramMap.get("creatPgm"));
			result += wb22Mapper.updateWbcPlan(dtlMap);

			// TASK 계획삭제
			result += wb22Mapper.deleteWbsTask(paramMap);

			List<Map<String, String>> selectTrgtWbsRsltList = wb22Mapper.selectTrgtWbsRsltList(paramMap);
			//---------------------------------------------------------------
			//첨부 화일 처리 권한체크 시작 -->파일 업로드, 삭제 권한 없으면 Exception 처리 됨
			//   필수값 :  jobType, userId, comonCd
			//---------------------------------------------------------------
			HashMap<String, String> param = new HashMap<>();
			param.put("userId", paramMap.get("userId"));

			HashMap<String, String> param2 = new HashMap<>();
			param2.putAll(paramMap);
			param2.put("fileTrgtTyp", "WB2201P02");

			// selectTrgtWbsRsltList 에서 FILE_TRGT_KEY 하나씩 꺼내서 처리
			if (selectTrgtWbsRsltList != null) {
				for (Map<String, String> trgt : selectTrgtWbsRsltList) {
					String fileTrgtKey = trgt.get("fileTrgtKey");
					if (fileTrgtKey == null || fileTrgtKey.isEmpty()) {
						continue;
					}

					// 현재 타겟키 세팅
					param2.put("fileTrgtKey", fileTrgtKey);

					// 해당 fileTrgtKey 에 매핑된 파일 전체 조회
					List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(param2);

					// 권한체크 + 삭제
					for (Map<String, String> deleteFile : deleteFileList) {
						// 삭제할 파일 하나씩 점검 필요(전체 목록에서 삭제 선택시 필요함)
						// 접근 권한 없으면 Exception 발생
						param.put("comonCd", deleteFile.get("comonCd"));  //삭제할 파일이 보관된 저장 위치 정보
						param.put("coCd", param2.get("coCd"));
						param.put("jobType", "fileDelete");
						cm15Svc.selectFileAuthCheck(param);

						//---------------------------------------------------------------
						// 첨부 화일 처리  실제 삭제
						//---------------------------------------------------------------
						cm08Svc.deleteFile(deleteFile.get("fileKey"));
					}
				}
			}
			//---------------------------------------------------------------
			//첨부 화일 처리  끝
			//---------------------------------------------------------------

			// 실적삭제
			result += wb22Mapper.deleteWbsRslt(paramMap);
		} else if ("mngId".equals(changeType) || "date".equals(changeType)) {
			// 담당자/일자 변경: 변경된 데이터 저장
			if (sharngArr != null && sharngArr.size() > 0) {
				for (Map<String, String> sharngMap : sharngArr) {
					// 변경된 데이터 업데이트
					result += wb22Mapper.wbsLevel1Update(sharngMap);
					// 실적 담당자 업데이트
					if (sharngMap.get("wbsPlanCodeId").equals(paramMap.get("wbsPlanCodeId"))) {
						sharngMap.put("wbsPlanCodeKind", paramMap.get("wbsPlanCodeId"));
						// level1 담당자로 TASK 담당자 일괄 수정
						result += wb22Mapper.wbsLevel2MngIdUpdate(sharngMap);
						// 실적이 있으면 실적테이블의 id도 수정
						result += wb22Mapper.wbsRsltsMngIdUpdate(sharngMap);
					}
				}
			}
		}

		return result;
	}

	@Override
	public List<Map<String, String>> wbsRsltsChkExist(Map<String, String> paramMap) {
		return wb22Mapper.wbsRsltsChkExist(paramMap);
	}


	@Override
	public int wb22OrdrsNoVersionUp(Map<String, String> paramMap, MultipartHttpServletRequest mRequest)throws Exception {
		// List<Map<String, String>> salesCdList = wb22Mapper.salesCdList(paramMap);

		int result = 0;
		Gson gsonDtl = new Gson();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>() {
		}.getType();
		List<Map<String, String>> dtlParam = gsonDtl.fromJson(paramMap.get("detailArr"), dtlMap);
		if (dtlParam != null && !dtlParam.isEmpty()) {
			for (Map<String, String> dtl : dtlParam) {
				if ("Y".equals(dtl.get("closeYn"))) {
					Map<String, String> param = new HashMap<>();
					param.put("userId", paramMap.get("userId"));
					param.put("coCd", dtl.get("coCd"));
					param.put("salesCd", dtl.get("salesCd"));
					param.put("beginDt", String.valueOf(dtl.get("beginDt")));
					param.put("acptncDt", String.valueOf(dtl.get("acptncDt")));
					param.put("reqreDaycnt", String.valueOf(dtl.get("reqreDaycnt")));
					List<Map<String, String>> selectWBS1Level = wb22Mapper.selectWBS1Level(param);
					if (selectWBS1Level != null && selectWBS1Level.size() > 0) {
						int i = 0;
						for (Map<String, String> level1Map : selectWBS1Level) {
							level1Map.put("seq", String.valueOf(i + 1));
							wb22Mapper.wbsVerUpInsert(level1Map);
							result++;
							i++;
						}
						Map<String, String> param2 = new HashMap<>();
						param2.put("newVerNo", String.valueOf(Integer.parseInt(dtl.get("planVerNo")) + 1));
						param2.put("verUpReason", paramMap.get("verUpReason"));
						param2.put("coCd", dtl.get("coCd"));
						param2.put("salesCd", dtl.get("salesCd"));
						param2.put("verNo", dtl.get("planVerNo"));

						wb22Mapper.wbsVerUpUpdate(param2);
					}
				}
			}
		}
		return result;
	}

	@Override
	public Map<String, String> selectWbsRsltsInfo(Map<String, String> paramMap) {
		return wb22Mapper.selectWbsRsltsInfo(paramMap);
	}

	@Override
	public List<Map<String, String>> selectSameOrdrsTaskList(Map<String, String> paramMap) {
		return wb22Mapper.selectSameOrdrsTaskList(paramMap);
	}

	@Override
	public List<Map<String, String>> selectSameOrdrsPlanList(Map<String, String> paramMap) {
		return wb22Mapper.selectSameOrdrsPlanList(paramMap);
	}

	private List<String> parseSyncSalesCdList(String syncSalesCdJson, String mainSalesCd) {
		List<String> result = new ArrayList<>();
		if (syncSalesCdJson == null || syncSalesCdJson.trim().isEmpty()) {
			return result;
		}
		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		Type listType = new TypeToken<ArrayList<String>>() {}.getType();
		List<String> rawList = gson.fromJson(syncSalesCdJson, listType);
		if (rawList == null || rawList.isEmpty()) {
			return result;
		}
		Set<String> seen = new HashSet<>();
		for (String sc : rawList) {
			String trimmed = toSafeStr(sc);
			if (trimmed.isEmpty() || trimmed.equals(mainSalesCd)) {
				continue;
			}
			if (seen.add(trimmed)) {
				result.add(trimmed);
			}
		}
		return result;
	}

	/**
	 * WB2201P01 동일 수주 내 체크된 타 설비 1레벨 일정계획 동시 저장 (Final Pre-Check + 단일 트랜잭션)
	 */
	private int syncLevel1PlanToTargets(Map<String, String> paramMap, List<Map<String, String>> level1Snapshot) throws Exception {
		String coCd = toSafeStr(paramMap.get("coCd"));
		String mainSalesCd = toSafeStr(paramMap.get("salesCd"));
		List<String> targetSalesCds = parseSyncSalesCdList(paramMap.get("syncSalesCdList"), mainSalesCd);
		if (targetSalesCds.isEmpty() || level1Snapshot == null || level1Snapshot.isEmpty()) {
			paramMap.put("syncCount", "0");
			return 0;
		}

		// 1. 주 설비 ORDRS_NO 실시간 조회
		Map<String, String> mainChkParam = new HashMap<>();
		mainChkParam.put("coCd", coCd);
		mainChkParam.put("salesCd", mainSalesCd);
		Map<String, Object> mainCheck = wb22Mapper.selectWbsPlanSyncPreCheck(mainChkParam);
		String mainOrdrsNo = (mainCheck != null) ? toSafeStr(mainCheck.get("ordrsNo")) : "";

		// 2. 타 설비 전체 Final Pre-Check
		List<Map<String, Object>> validatedTargets = new ArrayList<>();
		boolean allowUnconfirmedSj = "Y".equals(paramMap.get("syncSaveOnly")) || "Y".equals(paramMap.get("syncAllowUnconfirmedSj"));
		for (String targetSalesCd : targetSalesCds) {
			Map<String, String> chkParam = new HashMap<>();
			chkParam.put("coCd", coCd);
			chkParam.put("salesCd", targetSalesCd);
			Map<String, Object> targetCheck = wb22Mapper.selectWbsPlanSyncPreCheck(chkParam);
			if (targetCheck == null) {
				throw new IllegalStateException("[" + targetSalesCd + "] 설비 정보를 찾을 수 없습니다.");
			}
			if (!mainOrdrsNo.isEmpty() && !mainOrdrsNo.equals(toSafeStr(targetCheck.get("ordrsNo")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 동일 수주 소속 설비가 아니므로 동시 일정 저장할 수 없습니다.");
			}
			if (!"Y".equals(toSafeStr(targetCheck.get("sjExistYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 등록된 과제가 없어 동시 일정 저장할 수 없습니다.");
			}
			if (!allowUnconfirmedSj && !"Y".equals(toSafeStr(targetCheck.get("sjCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제정보가 미확정 상태이므로 동시 일정 저장할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("sjEndYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제 마감된 설비이므로 동시 일정 저장할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("evlCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제가 평가 완료되어 동시 일정 저장할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("planCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 이미 일정이 확정되어 동시 일정 저장할 수 없습니다.");
			}
			validatedTargets.add(targetCheck);
		}

		// 3. 사전 검증 통과한 타 설비들에 1레벨 일정계획 동기화
		String yearVal = toSafeStr(paramMap.get("year"));
		String userId = toSafeStr(paramMap.get("userId"));
		int syncResult = 0;

		for (Map<String, Object> targetCheck : validatedTargets) {
			String targetSalesCd = toSafeStr(targetCheck.get("salesCd"));
			String targetPlanVerNo = toSafeStr(targetCheck.get("planVerNo"));
			if (targetPlanVerNo.isEmpty()) {
				targetPlanVerNo = "1";
			}
			String targetPlanExcept = resolvePlanExcept(coCd, targetSalesCd, null);
			boolean targetPlanExceptActive = isPlanExceptActive(targetPlanExcept);

			int idx = 0;
			for (Map<String, String> srcRow : level1Snapshot) {
				String wbsPlanCodeId = toSafeStr(srcRow.get("wbsPlanCodeId"));
				if (wbsPlanCodeId.isEmpty()) {
					idx++;
					continue;
				}
				String mngId = toSafeStr(srcRow.get("wbsPlanMngId"));
				String sortNo = toSafeStr(srcRow.get("sortNo"));
				if (sortNo.isEmpty()) {
					sortNo = String.valueOf(idx + 1);
				}

				String targetCreatId = userId.isEmpty() ? toSafeStr(srcRow.get("creatId")) : userId;
				String targetCreatPgm = toSafeStr(srcRow.get("creatPgm")).isEmpty() ? "WB2201M01" : toSafeStr(srcRow.get("creatPgm"));
				boolean isTargetPlanExceptLocked = targetPlanExceptActive && isPlanExceptExcludedCode(targetPlanExcept, wbsPlanCodeId);

				Map<String, String> targetMap = new HashMap<>();
				targetMap.put("coCd", coCd);
				targetMap.put("salesCd", targetSalesCd);
				targetMap.put("wbsPlanCodeId", wbsPlanCodeId);
				targetMap.put("wbsPlanMngId", mngId);
				targetMap.put("wbsPlansDt", toSafeStr(srcRow.get("wbsPlansDt")));
				targetMap.put("wbsPlaneDt", toSafeStr(srcRow.get("wbsPlaneDt")));
				targetMap.put("daycnt", toSafeStr(srcRow.get("daycnt")));
				targetMap.put("wbsPlanStsCodeId", toSafeStr(srcRow.get("wbsPlanStsCodeId")));
				targetMap.put("chgReason", toSafeStr(srcRow.get("chgReason")));
				targetMap.put("creatId", targetCreatId);
				targetMap.put("creatPgm", targetCreatPgm);
				targetMap.put("sortNo", sortNo);
				targetMap.put("seq", sortNo);
				targetMap.put("verNo", targetPlanVerNo);

				Map<String, String> findParam = new HashMap<>();
				findParam.put("coCd", coCd);
				findParam.put("salesCd", targetSalesCd);
				findParam.put("wbsPlanCodeId", wbsPlanCodeId);
				Map<String, String> existingRow = wb22Mapper.selectWbsPlanTarget(findParam);
				String existingKey = (existingRow != null) ? toSafeStr(((Map<?, ?>) existingRow).get("fileTrgtKey")) : "";

				if (!existingKey.isEmpty()) {
					targetMap.put("fileTrgtKey", existingKey);
					targetMap.put("wbsPlanCodeKind", wbsPlanCodeId);
					boolean shouldClearTarget = isTargetPlanExceptLocked || mngId.isEmpty();
					if (shouldClearTarget) {
						// 타 설비 해당 단계의 문제(TB_WB24M02) 등록 여부 실시간 점검 후 미등록 TASK 및 1레벨만 정리
						StageCleanupResult cleanup = cleanupStageLevel2RespectingIssues(
								coCd, targetSalesCd, wbsPlanCodeId, targetCreatId, targetCreatPgm);
						syncResult += cleanup.deletedCount;
						if (!cleanup.hasIssue) {
							if (isTargetPlanExceptLocked) {
								clearLevel1MapFields(targetMap);
							}
							syncResult += wb22Mapper.wbsLevel1Update(targetMap);
						}
					} else {
						syncResult += wb22Mapper.wbsLevel1Update(targetMap);
						syncResult += wb22Mapper.wbsLevel2MngIdUpdate(targetMap);
						syncResult += wb22Mapper.wbsRsltsMngIdUpdate(targetMap);
					}
				} else {
					if (isTargetPlanExceptLocked) {
						clearLevel1MapFields(targetMap);
					}
					Map<String, String> seqParam = new HashMap<>();
					seqParam.put("year", yearVal);
					seqParam.put("coCd", coCd);
					String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(seqParam);
					String fileTrgtKey = wb22Mapper.selectWbsSeqNext(seqParam);
					targetMap.put("wbsPlanNo", wbsPlanNo);
					targetMap.put("fileTrgtKey", fileTrgtKey);
					syncResult += wb22Mapper.wbsLevel1Insert(targetMap);
				}
				idx++;
			}
		}

		paramMap.put("syncCount", String.valueOf(validatedTargets.size()));
		return syncResult;
	}

	/**
	 * WB2201P01 동일 수주 내 체크된 타 설비 1레벨 일정계획 동시 확정 (Final Pre-Check + 단일 트랜잭션)
	 */
	private int syncLevel1ConfirmToTargets(Map<String, String> paramMap, List<Map<String, String>> sharngArr) {
		if (sharngArr == null || sharngArr.isEmpty()) {
			paramMap.put("syncCount", "0");
			return 0;
		}
		Map<String, String> firstRow = sharngArr.get(0);
		String flag = toSafeStr(firstRow.get("flag"));
		if (!"Y".equals(flag)) {
			paramMap.put("syncCount", "0");
			return 0;
		}
		String coCd = toSafeStr(paramMap.get("coCd"));
		if (coCd.isEmpty()) {
			coCd = toSafeStr(firstRow.get("coCd"));
		}
		String mainSalesCd = toSafeStr(paramMap.get("salesCd"));
		if (mainSalesCd.isEmpty()) {
			mainSalesCd = toSafeStr(firstRow.get("salesCd"));
		}
		List<String> targetSalesCds = parseSyncSalesCdList(paramMap.get("syncSalesCdList"), mainSalesCd);
		if (targetSalesCds.isEmpty()) {
			paramMap.put("syncCount", "0");
			return 0;
		}

		Map<String, String> mainChkParam = new HashMap<>();
		mainChkParam.put("coCd", coCd);
		mainChkParam.put("salesCd", mainSalesCd);
		Map<String, Object> mainCheck = wb22Mapper.selectWbsPlanSyncPreCheck(mainChkParam);
		String mainOrdrsNo = (mainCheck != null) ? toSafeStr(mainCheck.get("ordrsNo")) : "";

		List<String> validatedSalesCds = new ArrayList<>();
		boolean allowUnconfirmedSj = "Y".equals(paramMap.get("syncAllowUnconfirmedSj"));
		for (String targetSalesCd : targetSalesCds) {
			Map<String, String> chkParam = new HashMap<>();
			chkParam.put("coCd", coCd);
			chkParam.put("salesCd", targetSalesCd);
			Map<String, Object> targetCheck = wb22Mapper.selectWbsPlanSyncPreCheck(chkParam);
			if (targetCheck == null) {
				throw new IllegalStateException("[" + targetSalesCd + "] 설비 정보를 찾을 수 없습니다.");
			}
			if (!mainOrdrsNo.isEmpty() && !mainOrdrsNo.equals(toSafeStr(targetCheck.get("ordrsNo")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 동일 수주 소속 설비가 아닙니다.");
			}
			if (!"Y".equals(toSafeStr(targetCheck.get("sjExistYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 등록된 과제가 없어 동시 확정할 수 없습니다.");
			}
			if (!allowUnconfirmedSj && !"Y".equals(toSafeStr(targetCheck.get("sjCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제정보가 미확정 상태이므로 동시 확정할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("sjEndYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제 마감된 설비이므로 동시 확정할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("evlCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제가 평가 완료되어 동시 확정할 수 없습니다.");
			}
			String planCntStr = toSafeStr(targetCheck.get("planCnt"));
			int planCnt = planCntStr.isEmpty() ? 0 : Integer.parseInt(planCntStr);
			if (planCnt <= 0) {
				throw new IllegalStateException("[" + targetSalesCd + "] 수립된 일정계획이 없어 동시 확정할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("planCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 이미 일정이 확정된 설비입니다.");
			}
			validatedSalesCds.add(targetSalesCd);
		}

		String creatId = toSafeStr(firstRow.get("creatId"));
		String creatPgm = toSafeStr(firstRow.get("creatPgm")).isEmpty() ? "WB2201M01" : toSafeStr(firstRow.get("creatPgm"));
		int syncResult = 0;

		for (String targetSalesCd : validatedSalesCds) {
			Map<String, String> confirmParam = new HashMap<>();
			confirmParam.put("coCd", coCd);
			confirmParam.put("salesCd", targetSalesCd);
			confirmParam.put("flag", "Y");
			confirmParam.put("creatId", creatId);
			confirmParam.put("creatPgm", creatPgm);
			syncResult += wb22Mapper.wbsLevel1confirmAll(confirmParam);

			for (Map<String, String> srcRow : sharngArr) {
				String wbsPlanCodeId = toSafeStr(srcRow.get("wbsPlanCodeId"));
				if (wbsPlanCodeId.isEmpty()) {
					continue;
				}
				String mngId = toSafeStr(srcRow.get("wbsPlanMngId"));
				Map<String, String> mngParam = new HashMap<>();
				mngParam.put("coCd", coCd);
				mngParam.put("salesCd", targetSalesCd);
				mngParam.put("wbsPlanCodeKind", wbsPlanCodeId);
				mngParam.put("wbsPlanMngId", mngId);
				if (!mngId.isEmpty()) {
					syncResult += wb22Mapper.wbsLevel2MngIdUpdate(mngParam);
				}
			}
		}

		paramMap.put("syncCount", String.valueOf(validatedSalesCds.size()));
		return syncResult;
	}

	/**
	 * WB2201P01/WB2101P01 동일 수주 내 체크된 타 설비 2레벨 TASK 계획 동시 수립/삭제 (Final Pre-Check + 단일 트랜잭션)
	 * - 주 설비와 동일한 계획 담당자(L1_MNG_ID)인 설비만 변경 허용
	 * - 기존 오류 검증(wbsLevel2InsertChk, 필수값/일자역전, 실적확정 수정·삭제 차단, 문제등록 삭제 차단) 동일 적용
	 */
	private int syncLevel2TasksToTargets(Map<String, String> paramMap, List<Map<String, String>> sharngArr, List<Map<String, String>> deleteRowArr) {
		String coCd = toSafeStr(paramMap.get("coCd"));
		String mainSalesCd = toSafeStr(paramMap.get("salesCd"));
		String wbsPlanCodeKind = toSafeStr(paramMap.get("wbsPlanCodeKind"));
		List<String> targetSalesCds = parseSyncSalesCdList(paramMap.get("syncSalesCdList"), mainSalesCd);
		if (targetSalesCds.isEmpty()) {
			paramMap.put("syncCount", "0");
			return 0;
		}

		// 0. TASK 입력 기본 정합성 검증 (주 설비와 동일 기준)
		if (sharngArr != null && !sharngArr.isEmpty()) {
			for (Map<String, String> srcTask : sharngArr) {
				String taskNm = toSafeStr(srcTask.get("wbsPlanCodeNm"));
				if (taskNm.isEmpty()) {
					throw new IllegalStateException("TASK 계획명이 비어 있어 동시 저장할 수 없습니다.");
				}
				String sDt = toSafeStr(srcTask.get("wbsPlansDt"));
				String eDt = toSafeStr(srcTask.get("wbsPlaneDt"));
				if (!sDt.isEmpty() && !eDt.isEmpty() && sDt.compareTo(eDt) > 0) {
					throw new IllegalStateException("'" + taskNm + "' TASK의 종료일자(" + eDt + ")가 시작일자(" + sDt + ")보다 이전일 수 없습니다.");
				}
			}
		}

		Map<String, String> mainChkParam = new HashMap<>();
		mainChkParam.put("coCd", coCd);
		mainChkParam.put("salesCd", mainSalesCd);
		mainChkParam.put("wbsPlanCodeKind", wbsPlanCodeKind);
		Map<String, Object> mainCheck = wb22Mapper.selectWbsPlanSyncPreCheck(mainChkParam);
		String mainOrdrsNo = (mainCheck != null) ? toSafeStr(mainCheck.get("ordrsNo")) : "";
		String mainL1MngId = (mainCheck != null) ? toSafeStr(mainCheck.get("l1MngId")) : "";

		// 1. 타 설비 전체 Final Pre-Check 및 기존 TASK 맵 캐싱
		List<Map<String, Object>> validatedTargets = new ArrayList<>();
		Map<String, Map<String, Map<String, String>>> targetExistingTaskMaps = new HashMap<>();

		for (String targetSalesCd : targetSalesCds) {
			Map<String, String> chkParam = new HashMap<>();
			chkParam.put("coCd", coCd);
			chkParam.put("salesCd", targetSalesCd);
			chkParam.put("wbsPlanCodeKind", wbsPlanCodeKind);
			Map<String, Object> targetCheck = wb22Mapper.selectWbsPlanSyncPreCheck(chkParam);
			if (targetCheck == null) {
				throw new IllegalStateException("[" + targetSalesCd + "] 설비 정보를 찾을 수 없습니다.");
			}
			if (!mainOrdrsNo.isEmpty() && !mainOrdrsNo.equals(toSafeStr(targetCheck.get("ordrsNo")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 동일 수주 소속 설비가 아닙니다.");
			}
			if (!"Y".equals(toSafeStr(targetCheck.get("sjCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제정보가 미확정 상태이므로 TASK를 동시 저장할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("sjEndYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제 마감된 설비이므로 TASK를 동시 저장할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("evlCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제가 평가 완료되어 TASK를 동시 저장할 수 없습니다.");
			}
			if (!"Y".equals(toSafeStr(targetCheck.get("l1CloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 해당 단계의 기본일정이 없거나 확정되지 않아 TASK를 동시 저장할 수 없습니다.");
			}
			String targetL1MngId = toSafeStr(targetCheck.get("l1MngId"));
			if (targetL1MngId.isEmpty()
					|| toSafeStr(targetCheck.get("l1PlansDt")).isEmpty()
					|| toSafeStr(targetCheck.get("l1PlaneDt")).isEmpty()) {
				throw new IllegalStateException("[" + targetSalesCd + "] 해당 단계의 기본일정(담당자/시작일/종료일)이 수립되지 않아 TASK를 동시 저장할 수 없습니다.");
			}
			// 기존 주 설비 저장 검증(wbsLevel2InsertChk) 동일 실행
			Map<String, String> targetInsertChkParam = new HashMap<>();
			targetInsertChkParam.put("salesCd", targetSalesCd);
			targetInsertChkParam.put("sjVerNo", toSafeStr(targetCheck.get("sjVerNo")));
			targetInsertChkParam.put("verNo", toSafeStr(targetCheck.get("planVerNo")));
			targetInsertChkParam.put("wbsPlanCodeKind", wbsPlanCodeKind);
			if (wb22Mapper.wbsLevel2InsertChk(targetInsertChkParam) == 0) {
				throw new IllegalStateException("[" + targetSalesCd + "] Task 계획을 저장할 수 없습니다. 과제/일정 확정 상태를 확인 후 다시 시도해주세요.");
			}
			// 계획 담당자 동일성 필수 검증
			if (mainL1MngId.isEmpty() || !mainL1MngId.equals(targetL1MngId)) {
				throw new IllegalStateException("[" + targetSalesCd + "] 해당 단계의 계획 담당자가 주 설비 담당자와 달라 TASK를 동시 변경할 수 없습니다.");
			}

			Map<String, String> l2Param = new HashMap<>();
			l2Param.put("coCd", coCd);
			l2Param.put("salesCd", targetSalesCd);
			l2Param.put("wbsPlanCodeKind", wbsPlanCodeKind);
			List<Map<String, String>> existingTasks = wb22Mapper.selectWBS2Level(l2Param);
			Map<String, Map<String, String>> byName = new HashMap<>();
			if (existingTasks != null) {
				for (Map<String, String> t : existingTasks) {
					String nm = toSafeStr(t.get("wbsPlanCodeNm"));
					if (!nm.isEmpty() && !byName.containsKey(nm)) {
						byName.put(nm, t);
					}
				}
			}

			// 실적 확정된 기존 TASK에 대한 수정 시도 차단 (주 설비 rsltsCloseYn == 'Y' 편집 잠금과 동일)
			if (sharngArr != null && !sharngArr.isEmpty()) {
				for (Map<String, String> srcTask : sharngArr) {
					String taskNm = toSafeStr(srcTask.get("wbsPlanCodeNm"));
					Map<String, String> matched = byName.get(taskNm);
					if (matched != null && "Y".equals(toSafeStr(matched.get("rsltsCloseYn")))) {
						boolean changed = !toSafeStr(srcTask.get("wbsPlansDt")).equals(toSafeStr(matched.get("wbsPlansDt")))
								|| !toSafeStr(srcTask.get("wbsPlaneDt")).equals(toSafeStr(matched.get("wbsPlaneDt")))
								|| !toSafeStr(srcTask.get("expectMh")).equals(toSafeStr(matched.get("expectMh")));
						if (changed) {
							throw new IllegalStateException("[" + targetSalesCd + "] '" + taskNm + "' TASK는 실적이 확정되어 수정할 수 없습니다.");
						}
					}
				}
			}

			// 삭제 대상 TASK 중 타 설비에 실적 확정/실적 등록/문제 등록이 존재하면 기존 화면 검증과 동일하게 차단
			if (deleteRowArr != null && !deleteRowArr.isEmpty()) {
				for (Map<String, String> delRow : deleteRowArr) {
					String delNm = toSafeStr(delRow.get("wbsPlanCodeNm"));
					Map<String, String> matchedDel = byName.get(delNm);
					if (matchedDel != null) {
						if ("Y".equals(toSafeStr(matchedDel.get("rsltsCloseYn")))) {
							throw new IllegalStateException("[" + targetSalesCd + "] '" + delNm + "' TASK는 실적이 확정되어 동시 삭제할 수 없습니다.");
						}
						if (!toSafeStr(matchedDel.get("rsltsFileTrgtKey")).isEmpty()) {
							throw new IllegalStateException("[" + targetSalesCd + "] '" + delNm + "' TASK에 실적이 등록되어 있어 동시 삭제할 수 없습니다.");
						}
						if (parsePositiveInt(matchedDel.get("pIssCnt")) > 0 || parsePositiveInt(matchedDel.get("rIssCnt")) > 0) {
							throw new IllegalStateException("[" + targetSalesCd + "] '" + delNm + "' TASK에 문제가 등록되어 있어 동시 삭제할 수 없습니다.");
						}
					}
				}
			}

			targetExistingTaskMaps.put(targetSalesCd, byName);
			validatedTargets.add(targetCheck);
		}

		// 2. 타 설비별 TASK 등록/수정/삭제 동기화
		String yearVal = toSafeStr(paramMap.get("year"));
		int syncResult = 0;

		for (Map<String, Object> targetCheck : validatedTargets) {
			String targetSalesCd = toSafeStr(targetCheck.get("salesCd"));
			String targetVerNo = toSafeStr(targetCheck.get("planVerNo"));
			if (targetVerNo.isEmpty()) {
				targetVerNo = "1";
			}
			String targetMngId = toSafeStr(targetCheck.get("l1MngId"));
			Map<String, Map<String, String>> existingByName = targetExistingTaskMaps.get(targetSalesCd);

			if (sharngArr != null && !sharngArr.isEmpty()) {
				int idx = 0;
				for (Map<String, String> srcTask : sharngArr) {
					String taskNm = toSafeStr(srcTask.get("wbsPlanCodeNm"));
					if (taskNm.isEmpty()) {
						idx++;
						continue;
					}
					String creatId = toSafeStr(srcTask.get("creatId"));
					String creatPgm = toSafeStr(srcTask.get("creatPgm")).isEmpty() ? "WB2201M01" : toSafeStr(srcTask.get("creatPgm"));
					String mngIdToUse = targetMngId.isEmpty() ? toSafeStr(srcTask.get("wbsPlanMngId")) : targetMngId;

					Map<String, String> taskParam = new HashMap<>();
					taskParam.put("coCd", coCd);
					taskParam.put("salesCd", targetSalesCd);
					taskParam.put("wbsPlanCodeKind", wbsPlanCodeKind);
					taskParam.put("wbsPlanCodeNm", taskNm);
					taskParam.put("verNo", targetVerNo);
					taskParam.put("seq", String.valueOf(idx + 1));
					taskParam.put("wbsPlanMngId", mngIdToUse);
					taskParam.put("wbsPlansDt", toSafeStr(srcTask.get("wbsPlansDt")));
					taskParam.put("wbsPlaneDt", toSafeStr(srcTask.get("wbsPlaneDt")));
					taskParam.put("daycnt", toSafeStr(srcTask.get("daycnt")));
					taskParam.put("expectMh", toSafeStr(srcTask.get("expectMh")));
					taskParam.put("wbsPlanStsCodeId", toSafeStr(srcTask.get("wbsPlanStsCodeId")));
					taskParam.put("creatId", creatId);
					taskParam.put("creatPgm", creatPgm);
					taskParam.put("verUpReason", toSafeStr(srcTask.get("verUpReason")));
					taskParam.put("revisedFinishDt", toSafeStr(srcTask.get("revisedFinishDt")));

					Map<String, String> matched = (existingByName != null) ? existingByName.get(taskNm) : null;
					if (matched != null && !toSafeStr(matched.get("fileTrgtKey")).isEmpty()) {
						// 실적 확정된 무변경 TASK 행은 덮어쓰지 않고 보존
						if (!"Y".equals(toSafeStr(matched.get("rsltsCloseYn")))) {
							taskParam.put("fileTrgtKey", toSafeStr(matched.get("fileTrgtKey")));
							syncResult += wb22Mapper.wbsLevel2Update(taskParam);
						}
					} else {
						Map<String, String> noParam = new HashMap<>();
						noParam.put("year", yearVal);
						noParam.put("coCd", coCd);
						String wbsPlanNo = wb22Mapper.selectMaxWbsPlanNo(noParam);
						String fileTrgtKey = wb22Mapper.selectWbsSeqNext(noParam);

						Map<String, String> codeParam = new HashMap<>();
						codeParam.put("coCd", coCd);
						codeParam.put("salesCd", targetSalesCd);
						codeParam.put("wbsPlanCodeKind", wbsPlanCodeKind);
						int nextCodeSeq = wb22Mapper.selectMaxWbsCode(codeParam);
						String codeSuffix = (nextCodeSeq < 10) ? ("0" + nextCodeSeq) : String.valueOf(nextCodeSeq);

						taskParam.put("wbsPlanNo", wbsPlanNo);
						taskParam.put("fileTrgtKey", fileTrgtKey);
						taskParam.put("wbsPlanCodeId", wbsPlanCodeKind + codeSuffix);
						syncResult += wb22Mapper.wbsLevel2Insert(taskParam);
					}
					idx++;
				}
			}

			if (deleteRowArr != null && !deleteRowArr.isEmpty() && existingByName != null) {
				for (Map<String, String> delRow : deleteRowArr) {
					String delNm = toSafeStr(delRow.get("wbsPlanCodeNm"));
					Map<String, String> matchedDel = existingByName.get(delNm);
					if (matchedDel != null && !toSafeStr(matchedDel.get("fileTrgtKey")).isEmpty()) {
						Map<String, String> delParam = new HashMap<>();
						delParam.put("fileTrgtKey", toSafeStr(matchedDel.get("fileTrgtKey")));
						syncResult += wb22Mapper.wbsLevel2Delete(delParam);
					}
				}
				if ("WBSCODE03".equals(wbsPlanCodeKind)) {
					Map<String, String> dwgCntParam = new HashMap<>();
					dwgCntParam.put("salesCd", targetSalesCd);
					if (wb22Mapper.selectWbsRsltsLevel2Count(dwgCntParam) == 0) {
						Map<String, String> dwgDelParam = new HashMap<>();
						dwgDelParam.put("coCd", coCd);
						dwgDelParam.put("salesCd", targetSalesCd);
						dwgDelParam.put("dwgNo", targetSalesCd);
						syncResult += dw02Mapper.deleteDrawDocItem(dwgDelParam);
					}
				}
			}
		}

		paramMap.put("syncCount", String.valueOf(validatedTargets.size()));
		return syncResult;
	}

	/**
	 * WB2201P01 동일 수주 내 체크된 타 설비 TASK 실적확정/확정취소 일괄 처리 (Final Pre-Check + 단일 트랜잭션)
	 */
	private int syncRsltsConfirmToTargets(Map<String, String> paramMap) {
		String coCd = toSafeStr(paramMap.get("coCd"));
		String mainSalesCd = toSafeStr(paramMap.get("salesCd"));
		String flag = toSafeStr(paramMap.get("flag"));
		String wbsPlanCodeKind = toSafeStr(paramMap.get("wbsPlanCodeKind"));
		String wbsPlanCodeNm = toSafeStr(paramMap.get("wbsPlanCodeNm"));
		String wbsPlanCodeId = toSafeStr(paramMap.get("wbsPlanCodeId"));

		List<String> targetSalesCds = parseSyncSalesCdList(paramMap.get("syncSalesCdList"), mainSalesCd);
		if (targetSalesCds.isEmpty()) {
			paramMap.put("syncCount", "0");
			return 0;
		}
		if (wbsPlanCodeKind.isEmpty() || wbsPlanCodeNm.isEmpty()) {
			throw new IllegalStateException("동시 실적확정 처리를 위한 TASK 식별 정보가 누락되었습니다.");
		}

		Map<String, String> mainChkParam = new HashMap<>();
		mainChkParam.put("coCd", coCd);
		mainChkParam.put("salesCd", mainSalesCd);
		mainChkParam.put("wbsPlanCodeKind", wbsPlanCodeKind);
		Map<String, Object> mainCheck = wb22Mapper.selectWbsPlanSyncPreCheck(mainChkParam);
		String mainOrdrsNo = (mainCheck != null) ? toSafeStr(mainCheck.get("ordrsNo")) : "";
		String mainL1MngId = (mainCheck != null) ? toSafeStr(mainCheck.get("l1MngId")) : "";

		List<Map<String, Object>> targetsToProcess = new ArrayList<>();
		for (String targetSalesCd : targetSalesCds) {
			Map<String, String> planChkParam = new HashMap<>();
			planChkParam.put("coCd", coCd);
			planChkParam.put("salesCd", targetSalesCd);
			planChkParam.put("wbsPlanCodeKind", wbsPlanCodeKind);
			Map<String, Object> targetPlanCheck = wb22Mapper.selectWbsPlanSyncPreCheck(planChkParam);
			String targetL1MngId = (targetPlanCheck != null) ? toSafeStr(targetPlanCheck.get("l1MngId")) : "";
			if (mainL1MngId.isEmpty() || !mainL1MngId.equals(targetL1MngId)) {
				throw new IllegalStateException("[" + targetSalesCd + "] 해당 단계의 계획 담당자가 주 설비 담당자와 달라 실적확정 상태를 동시 변경할 수 없습니다.");
			}

			Map<String, String> chkParam = new HashMap<>();
			chkParam.put("coCd", coCd);
			chkParam.put("salesCd", targetSalesCd);
			chkParam.put("wbsPlanCodeKind", wbsPlanCodeKind);
			chkParam.put("wbsPlanCodeNm", wbsPlanCodeNm);
			chkParam.put("wbsPlanCodeId", wbsPlanCodeId);

			Map<String, Object> targetInfo = wb22Mapper.selectTargetTaskRsltsForConfirm(chkParam);
			if (targetInfo == null) {
				throw new IllegalStateException("[" + targetSalesCd + "] 설비 정보를 찾을 수 없습니다.");
			}
			if (!mainOrdrsNo.isEmpty() && !mainOrdrsNo.equals(toSafeStr(targetInfo.get("ordrsNo")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 동일 수주 소속 설비가 아닙니다.");
			}
			if ("Y".equals(toSafeStr(targetInfo.get("sjEndYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제 마감된 설비이므로 실적확정 상태를 변경할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetInfo.get("evlCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제가 평가 완료되어 실적확정 상태를 변경할 수 없습니다.");
			}
			if (toSafeStr(targetInfo.get("wbsPlanNo")).isEmpty()) {
				throw new IllegalStateException("[" + targetSalesCd + "] 동일한 TASK('" + wbsPlanCodeNm + "')가 존재하지 않습니다.");
			}
			String rsltsKey = toSafeStr(targetInfo.get("rsltsFileTrgtKey"));
			if (rsltsKey.isEmpty()) {
				throw new IllegalStateException("[" + targetSalesCd + "] 해당 TASK의 실적이 등록되어 있지 않아 일괄 " + ("Y".equals(flag) ? "실적확정" : "확정취소") + "할 수 없습니다.");
			}
			String curCloseYn = toSafeStr(targetInfo.get("rsltsCloseYn"));
			if ("Y".equals(flag)) {
				if ("Y".equals(curCloseYn)) {
					continue; // 이미 확정 상태는 중복 처리 생략
				}
				String rateStr = toSafeStr(targetInfo.get("wbsRsltsRate"));
				double rateVal = rateStr.isEmpty() ? 0 : Double.parseDouble(rateStr);
				if (rateVal < 100) {
					throw new IllegalStateException("[" + targetSalesCd + "] 해당 TASK의 진척율(" + rateStr + "%)이 100% 미만이어서 일괄 실적확정할 수 없습니다.");
				}
			} else {
				if (!"Y".equals(curCloseYn)) {
					continue; // 이미 미확정 상태는 생략
				}
			}
			targetsToProcess.add(targetInfo);
		}

		int syncResult = 0;
		for (Map<String, Object> targetInfo : targetsToProcess) {
			String targetSalesCd = toSafeStr(targetInfo.get("salesCd"));
			Map<String, String> targetParam = new HashMap<>(paramMap);
			targetParam.put("salesCd", targetSalesCd);
			targetParam.put("dwgNo", targetSalesCd);
			targetParam.put("rsltsFileTrgtKey", toSafeStr(targetInfo.get("rsltsFileTrgtKey")));
			targetParam.put("wbsRsltsNo", toSafeStr(targetInfo.get("wbsRsltsNo")));
			if (!toSafeStr(targetInfo.get("wbsRsltseDt")).isEmpty()) {
				targetParam.put("relDt", toSafeStr(targetInfo.get("wbsRsltseDt")));
			}

			syncResult += wb22Mapper.wbsRsltsconfirm(targetParam);

			if ("WBSCODE03".equals(wbsPlanCodeKind)) {
				if ("Y".equals(flag)) {
					int closeYnChk = wb22Mapper.wbsRsltsCloseChk(targetParam);
					if (closeYnChk == 1) {
						syncResult += dw02Mapper.updateRelDtNew(targetParam);
					}
				} else {
					wb22Mapper.deleteDesignShare(targetParam);
					syncResult += dw02Mapper.updateRelDtInit(targetParam);
				}
			}
		}

		paramMap.put("syncCount", String.valueOf(targetsToProcess.size()));
		return syncResult;
	}

	/**
	 * WB2201P01/WB2101P01 동일 수주 내 체크된 타 설비 1레벨 일정계획 동시 Ver.Up (Final Pre-Check + 단일 트랜잭션)
	 * 각 설비별 현재 최신 확정 버전(VER_NO)을 이력(TB_WB22M01_HIST)에 적재하고 VER_NO + 1 / CLOSE_YN = 'N' 처리
	 */
	private int syncWbsVerUpToTargets(Map<String, String> paramMap, List<Map<String, String>> sharngArr) {
		String coCd = toSafeStr(paramMap.get("coCd"));
		String mainSalesCd = toSafeStr(paramMap.get("salesCd"));
		String verUpReason = toSafeStr(paramMap.get("verUpReason"));
		String userId = toSafeStr(paramMap.get("userId"));
		if (userId.isEmpty() && sharngArr != null && !sharngArr.isEmpty()) {
			userId = toSafeStr(sharngArr.get(0).get("creatId"));
		}

		List<String> targetSalesCds = parseSyncSalesCdList(paramMap.get("syncSalesCdList"), mainSalesCd);
		if (targetSalesCds.isEmpty()) {
			paramMap.put("syncCount", "0");
			return 0;
		}

		// 1. 주 설비 ORDRS_NO 실시간 조회
		Map<String, String> mainChkParam = new HashMap<>();
		mainChkParam.put("coCd", coCd);
		mainChkParam.put("salesCd", mainSalesCd);
		Map<String, Object> mainCheck = wb22Mapper.selectWbsPlanSyncPreCheck(mainChkParam);
		String mainOrdrsNo = (mainCheck != null) ? toSafeStr(mainCheck.get("ordrsNo")) : "";

		// 2. 타 설비 전체 Final Pre-Check (모든 대상 검증 통과 후 일괄 반영)
		List<Map<String, Object>> validatedTargets = new ArrayList<>();
		for (String targetSalesCd : targetSalesCds) {
			Map<String, String> chkParam = new HashMap<>();
			chkParam.put("coCd", coCd);
			chkParam.put("salesCd", targetSalesCd);
			Map<String, Object> targetCheck = wb22Mapper.selectWbsPlanSyncPreCheck(chkParam);
			if (targetCheck == null) {
				throw new IllegalStateException("[" + targetSalesCd + "] 설비 정보를 찾을 수 없습니다.");
			}
			if (!mainOrdrsNo.isEmpty() && !mainOrdrsNo.equals(toSafeStr(targetCheck.get("ordrsNo")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 동일 수주 소속 설비가 아니므로 동시 Ver.Up할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("sjEndYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제 마감된 설비이므로 동시 Ver.Up할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("evlCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제가 평가 완료되어 동시 Ver.Up할 수 없습니다.");
			}
			if (!"Y".equals(toSafeStr(targetCheck.get("planCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 일정이 미확정 상태이므로 동시 Ver.Up할 수 없습니다.");
			}
			String targetVerNo = toSafeStr(targetCheck.get("planVerNo"));
			if (targetVerNo.isEmpty()) {
				throw new IllegalStateException("[" + targetSalesCd + "] 확정된 일정 버전 정보를 확인할 수 없습니다.");
			}

			Map<String, String> l1Param = new HashMap<>();
			l1Param.put("coCd", coCd);
			l1Param.put("salesCd", targetSalesCd);
			l1Param.put("verNo", targetVerNo);
			List<Map<String, Object>> level1Rows = wb22Mapper.selectTargetLevel1ForVerUp(l1Param);
			if (level1Rows == null || level1Rows.isEmpty()) {
				throw new IllegalStateException("[" + targetSalesCd + "] 확정된 1레벨 일정 내역이 없어 동시 Ver.Up할 수 없습니다.");
			}

			Map<String, String> verParam = new HashMap<>();
			verParam.put("coCd", coCd);
			verParam.put("salesCd", targetSalesCd);
			List<Map<String, String>> nextVerList = wb22Mapper.selectVerNoNext(verParam);
			String nextVerNo = (nextVerList == null || nextVerList.isEmpty()) ? "" : toSafeStr(((Map<String, ?>) nextVerList.get(0)).get("verNo"));
			if (nextVerNo.isEmpty()) {
				throw new IllegalStateException("[" + targetSalesCd + "] 다음 일정 버전 번호를 조회할 수 없습니다.");
			}

			Map<String, Object> targetBundle = new HashMap<>();
			targetBundle.put("salesCd", targetSalesCd);
			targetBundle.put("verNo", targetVerNo);
			targetBundle.put("newVerNo", nextVerNo);
			targetBundle.put("level1Rows", level1Rows);
			validatedTargets.add(targetBundle);
		}

		// 3. 타 설비별 이력 적재 및 버전업 업데이트
		int syncResult = 0;
		for (Map<String, Object> bundle : validatedTargets) {
			String targetSalesCd = toSafeStr(bundle.get("salesCd"));
			String targetVerNo = toSafeStr(bundle.get("verNo"));
			String targetNewVerNo = toSafeStr(bundle.get("newVerNo"));
			@SuppressWarnings("unchecked")
			List<Map<String, Object>> level1Rows = (List<Map<String, Object>>) bundle.get("level1Rows");

			int i = 0;
			for (Map<String, Object> l1Row : level1Rows) {
				String daycnt = toSafeStr(l1Row.get("daycnt"));
				if (daycnt.isEmpty()) {
					daycnt = "0";
				}
				String stsCodeId = toSafeStr(l1Row.get("wbsPlanStsCodeId"));
				if (stsCodeId.isEmpty()) {
					stsCodeId = "WBSPLANSTS10";
				}
				Map<String, String> histMap = new HashMap<>();
				histMap.put("fileTrgtKey", toSafeStr(l1Row.get("fileTrgtKey")));
				histMap.put("coCd", coCd);
				histMap.put("wbsPlanNo", toSafeStr(l1Row.get("wbsPlanNo")));
				histMap.put("wbsPlanCodeId", toSafeStr(l1Row.get("wbsPlanCodeId")));
				histMap.put("salesCd", targetSalesCd);
				histMap.put("verNo", targetVerNo);
				histMap.put("seq", String.valueOf(i + 1));
				histMap.put("wbsPlanMngId", toSafeStr(l1Row.get("wbsPlanMngId")));
				histMap.put("wbsPlansDt", toSafeStr(l1Row.get("wbsPlansDt")));
				histMap.put("wbsPlaneDt", toSafeStr(l1Row.get("wbsPlaneDt")));
				histMap.put("daycnt", daycnt);
				histMap.put("wbsPlanStsCodeId", stsCodeId);
				histMap.put("closeYn", "Y");
				histMap.put("creatId", userId);
				histMap.put("verUpReason", verUpReason);
				histMap.put("verUpReasonb", verUpReason);
				syncResult += wb22Mapper.wbsVerUpInsert(histMap);
				i++;
			}

			Map<String, String> updParam = new HashMap<>();
			updParam.put("coCd", coCd);
			updParam.put("salesCd", targetSalesCd);
			updParam.put("verNo", targetVerNo);
			updParam.put("newVerNo", targetNewVerNo);
			updParam.put("verUpReason", verUpReason);
			wb22Mapper.wbsVerUpUpdate(updParam);
		}

		paramMap.put("syncCount", String.valueOf(validatedTargets.size()));
		return syncResult;
	}

	/**
	 * WB2201P01/WB2101P01/WB2101P02 동일 수주 내 체크된 타 설비 1레벨 변경사유(CHG_REASON) 동시 저장 (Final Pre-Check + 단일 트랜잭션)
	 * - 해당 설비 및 대상 단계의 일정계획(시작일/종료일)이 실제로 존재하는 경우에만 저장
	 * - 일정계획이 없는 설비/단계는 저장하지 않고 skippedTargets 로 반환하여 미반영 사유를 정확히 집계
	 */
	private int syncWbsChangesToTargets(Map<String, String> paramMap, List<Map<String, String>> changedDataList) {
		String coCd = toSafeStr(paramMap.get("coCd"));
		String mainSalesCd = toSafeStr(paramMap.get("salesCd"));
		List<String> targetSalesCds = parseSyncSalesCdList(paramMap.get("syncSalesCdList"), mainSalesCd);
		if (targetSalesCds.isEmpty() || changedDataList == null || changedDataList.isEmpty()) {
			paramMap.put("syncCount", "0");
			paramMap.put("syncedSalesCds", "[]");
			paramMap.put("skippedTargets", "[]");
			return 0;
		}

		// 1. 주 설비 ORDRS_NO 실시간 조회
		Map<String, String> mainChkParam = new HashMap<>();
		mainChkParam.put("coCd", coCd);
		mainChkParam.put("salesCd", mainSalesCd);
		Map<String, Object> mainCheck = wb22Mapper.selectWbsPlanSyncPreCheck(mainChkParam);
		String mainOrdrsNo = (mainCheck != null) ? toSafeStr(mainCheck.get("ordrsNo")) : "";

		// 2. 타 설비 전체 Final Pre-Check 및 일정계획이 있는 매칭 행만 수집
		List<Map<String, String>> targetUpdateMaps = new ArrayList<>();
		List<String> syncedSalesCds = new ArrayList<>();
		List<Map<String, String>> skippedTargets = new ArrayList<>();

		for (String targetSalesCd : targetSalesCds) {
			Map<String, String> chkParam = new HashMap<>();
			chkParam.put("coCd", coCd);
			chkParam.put("salesCd", targetSalesCd);
			Map<String, Object> targetCheck = wb22Mapper.selectWbsPlanSyncPreCheck(chkParam);
			if (targetCheck == null) {
				throw new IllegalStateException("[" + targetSalesCd + "] 설비 정보를 찾을 수 없습니다.");
			}
			if (!mainOrdrsNo.isEmpty() && !mainOrdrsNo.equals(toSafeStr(targetCheck.get("ordrsNo")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 동일 수주 소속 설비가 아니므로 변경사유를 동시 저장할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("sjEndYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제 마감된 설비이므로 변경사유를 동시 저장할 수 없습니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("evlCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제가 평가 완료되어 변경사유를 동시 저장할 수 없습니다.");
			}
			String planCntStr = toSafeStr(targetCheck.get("planCnt"));
			int planCnt = planCntStr.isEmpty() ? 0 : Integer.parseInt(planCntStr);
			if (planCnt <= 0) {
				Map<String, String> skip = new HashMap<>();
				skip.put("salesCd", targetSalesCd);
				skip.put("reason", "일정계획 없음");
				skippedTargets.add(skip);
				continue;
			}

			int matchedStageCnt = 0;
			for (Map<String, String> chg : changedDataList) {
				String wbsPlanCodeId = toSafeStr(chg.get("wbsPlanCodeId"));
				if (wbsPlanCodeId.isEmpty()) {
					continue;
				}
				Map<String, String> findParam = new HashMap<>();
				findParam.put("coCd", coCd);
				findParam.put("salesCd", targetSalesCd);
				findParam.put("wbsPlanCodeId", wbsPlanCodeId);
				Map<String, ?> existing = wb22Mapper.selectWbsPlanTarget(findParam);
				if (hasValidStageSchedule(existing)) {
					Map<String, String> upd = new HashMap<>();
					upd.put("coCd", coCd);
					upd.put("salesCd", targetSalesCd);
					upd.put("fileTrgtKey", toSafeStr(existing.get("fileTrgtKey")));
					upd.put("chgReason", chg.get("chgReason") == null ? "" : chg.get("chgReason"));
					targetUpdateMaps.add(upd);
					matchedStageCnt++;
				}
			}

			if (matchedStageCnt > 0) {
				if (!syncedSalesCds.contains(targetSalesCd)) {
					syncedSalesCds.add(targetSalesCd);
				}
			} else {
				Map<String, String> skip = new HashMap<>();
				skip.put("salesCd", targetSalesCd);
				skip.put("reason", "해당 단계 일정없음");
				skippedTargets.add(skip);
			}
		}

		// 3. 일정계획이 존재하는 타 설비 변경사유만 일괄 반영
		int syncResult = 0;
		for (Map<String, String> upd : targetUpdateMaps) {
			syncResult += wb22Mapper.updateWbsChanges(upd);
		}
		Gson gson = new Gson();
		paramMap.put("syncCount", String.valueOf(syncedSalesCds.size()));
		paramMap.put("syncedSalesCds", gson.toJson(syncedSalesCds));
		paramMap.put("skippedTargets", gson.toJson(skippedTargets));
		return syncResult;
	}

	private boolean hasValidStageSchedule(Map<String, ?> row) {
		if (row == null) {
			return false;
		}
		return !toSafeStr(row.get("fileTrgtKey")).isEmpty()
				&& !toSafeStr(row.get("wbsPlansDt")).isEmpty()
				&& !toSafeStr(row.get("wbsPlaneDt")).isEmpty();
	}

	private static final List<String> PLAN_EXCEPT_EXCLUDED_CODES = Arrays.asList(
			"WBSCODE11", "WBSCODE12", "WBSCODE13", "WBSCODE14");
	private static final List<String> PLAN_EXCEPT02_EXCLUDED_CODES = Arrays.asList(
			"WBSCODE13", "WBSCODE14");

	private static class StageCleanupResult {
		final int deletedCount;
		final boolean hasIssue;

		StageCleanupResult(int deletedCount, boolean hasIssue) {
			this.deletedCount = deletedCount;
			this.hasIssue = hasIssue;
		}
	}

	private boolean isPlanExceptActive(String planExcept) {
		String val = toSafeStr(planExcept);
		return !val.isEmpty() && !"PLANEXCEPT01".equals(val);
	}

	private List<String> getPlanExceptExcludedCodes(String planExcept) {
		String val = toSafeStr(planExcept);
		if (val.isEmpty() || "PLANEXCEPT01".equals(val)) {
			return Collections.emptyList();
		}
		// PLANEXCEPT02(배송으로 작업종료(설치없음)): 출고(WBSCODE11)·도착(WBSCODE12)은 허용, 설치시운전(WBSCODE13, WBSCODE14)만 제외
		if ("PLANEXCEPT02".equals(val)) {
			return PLAN_EXCEPT02_EXCLUDED_CODES;
		}
		return PLAN_EXCEPT_EXCLUDED_CODES;
	}

	private boolean isPlanExceptExcludedCode(String planExcept, String wbsPlanCodeId) {
		return getPlanExceptExcludedCodes(planExcept).contains(toSafeStr(wbsPlanCodeId));
	}

	private void clearLevel1MapFields(Map<String, String> map) {
		if (map == null) {
			return;
		}
		map.put("wbsPlanMngId", "");
		map.put("wbsPlansDt", "");
		map.put("wbsPlaneDt", "");
		map.put("daycnt", "");
		map.put("chgReason", "");
		if (toSafeStr(map.get("wbsPlanStsCodeId")).isEmpty()) {
			map.put("wbsPlanStsCodeId", "WBSPLANSTS10");
		}
	}

	private String resolvePlanExcept(String coCd, String salesCd, String explicitPlanExcept) {
		String explicit = toSafeStr(explicitPlanExcept);
		if (!explicit.isEmpty()) {
			return explicit;
		}
		if (toSafeStr(coCd).isEmpty() || toSafeStr(salesCd).isEmpty()) {
			return "";
		}
		Map<String, String> sjParam = new HashMap<>();
		sjParam.put("coCd", coCd);
		sjParam.put("salesCd", salesCd);
		Map<String, String> sjInfo = wb22Mapper.selectSjInfo(sjParam);
		return (sjInfo != null) ? toSafeStr(((Map<?, ?>) sjInfo).get("planExcept")) : "";
	}

	/**
	 * 특정 1레벨 단계(WBS_PLAN_CODE_KIND)의 하위 2레벨 TASK를 정리하되,
	 * 문제(TB_WB24M02)가 등록된 TASK는 절대 삭제/초기화하지 않고 보존한다.
	 */
	private StageCleanupResult cleanupStageLevel2RespectingIssues(
			String coCd, String salesCd, String stageCodeId, String userId, String pgmId) throws Exception {
		String safeCoCd = toSafeStr(coCd);
		String safeSalesCd = toSafeStr(salesCd);
		String safeStageCodeId = toSafeStr(stageCodeId);
		if (safeCoCd.isEmpty() || safeSalesCd.isEmpty() || safeStageCodeId.isEmpty()) {
			return new StageCleanupResult(0, false);
		}

		Map<String, String> l2Param = new HashMap<>();
		l2Param.put("coCd", safeCoCd);
		l2Param.put("salesCd", safeSalesCd);
		l2Param.put("wbsPlanCodeKind", safeStageCodeId);
		List<Map<String, String>> l2List = wb22Mapper.selectWBS2Level(l2Param);

		Map<String, String> issParam = new HashMap<>();
		issParam.put("salesCd", safeSalesCd);
		issParam.put("wbsPlanCodeId", safeStageCodeId);
		int stageIssueCnt = wb22Mapper.wbsIssueExistChk(issParam);

		List<Map<String, String>> deletableTasks = new ArrayList<>();
		int issueTaskCnt = 0;
		if (l2List != null) {
			for (Map<String, String> task : l2List) {
				int pIssCnt = parsePositiveInt(((Map<?, ?>) task).get("pIssCnt"));
				int rIssCnt = parsePositiveInt(((Map<?, ?>) task).get("rIssCnt"));
				if (pIssCnt > 0 || rIssCnt > 0) {
					issueTaskCnt++;
				} else {
					deletableTasks.add(task);
				}
			}
		}

		boolean hasStageIssue = (issueTaskCnt > 0 || stageIssueCnt > 0);
		// 단계 단위로 문제가 등록되어 있으나 개별 TASK 매칭이 안 된 경우 안전상 전체 TASK 보존
		if (stageIssueCnt > 0 && issueTaskCnt == 0) {
			return new StageCleanupResult(0, true);
		}

		int deleted = 0;
		for (Map<String, String> task : deletableTasks) {
			String taskKey = toSafeStr(((Map<?, ?>) task).get("fileTrgtKey"));
			if (taskKey.isEmpty()) {
				continue;
			}
			// 연결된 실적이 있으면 실적 및 첨부파일 선행 정리 (wbsRsltsDelete는 TB_WB22M01 서브쿼리 참조)
			String rsltsKey = toSafeStr(((Map<?, ?>) task).get("rsltsFileTrgtKey"));
			if (!rsltsKey.isEmpty()) {
				Map<String, String> rsltDelParam = new HashMap<>();
				rsltDelParam.put("fileTrgtKey", taskKey);
				wb22Mapper.wbsRsltsDelete(rsltDelParam);

				Map<String, String> fileListParam = new HashMap<>();
				fileListParam.put("coCd", safeCoCd);
				fileListParam.put("fileTrgtTyp", "WB2201P02");
				fileListParam.put("fileTrgtKey", rsltsKey);
				List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(fileListParam);
				if (deleteFileList != null && !deleteFileList.isEmpty()) {
					for (Map<String, String> deleteFile : deleteFileList) {
						Map<String, String> authParam = new HashMap<>();
						authParam.put("coCd", safeCoCd);
						authParam.put("userId", toSafeStr(userId));
						authParam.put("comonCd", toSafeStr(((Map<?, ?>) deleteFile).get("comonCd")));
						authParam.put("jobType", "fileDelete");
						cm15Svc.selectFileAuthCheck(authParam);
						cm08Svc.deleteFile(toSafeStr(((Map<?, ?>) deleteFile).get("fileKey")));
					}
				}
			}
			Map<String, String> delParam = new HashMap<>();
			delParam.put("fileTrgtKey", taskKey);
			deleted += wb22Mapper.wbsLevel2Delete(delParam);
		}

		return new StageCleanupResult(deleted, hasStageIssue);
	}

	/**
	 * 일정예외사항(planExcept != 'PLANEXCEPT01') 저장 시 제외 대상 공정(WBSCODE11~14)의
	 * 1레벨 일정/담당자 및 하위 세부 TASK를 일괄 정리한다.
	 * 단, 문제가 등록된 TASK 및 해당 상위 단계의 일정/담당자는 보존한다.
	 */
	@Override
	public int cleanupPlanExceptExcludedStages(
			String coCd, String salesCd, String planExcept, String userId, String pgmId) throws Exception {
		String safeCoCd = toSafeStr(coCd);
		String safeSalesCd = toSafeStr(salesCd);
		if (safeCoCd.isEmpty() || safeSalesCd.isEmpty() || !isPlanExceptActive(planExcept)) {
			return 0;
		}
		String safeUserId = toSafeStr(userId);
		String safePgmId = toSafeStr(pgmId).isEmpty() ? "WB2201P01" : toSafeStr(pgmId);
		int total = 0;

		for (String stageCodeId : getPlanExceptExcludedCodes(planExcept)) {
			StageCleanupResult cleanup = cleanupStageLevel2RespectingIssues(
					safeCoCd, safeSalesCd, stageCodeId, safeUserId, safePgmId);
			total += cleanup.deletedCount;

			if (!cleanup.hasIssue) {
				Map<String, String> findParam = new HashMap<>();
				findParam.put("coCd", safeCoCd);
				findParam.put("salesCd", safeSalesCd);
				findParam.put("wbsPlanCodeId", stageCodeId);
				Map<String, String> existingRow = wb22Mapper.selectWbsPlanTarget(findParam);
				String existingKey = (existingRow != null) ? toSafeStr(((Map<?, ?>) existingRow).get("fileTrgtKey")) : "";
				if (!existingKey.isEmpty()) {
					Map<String, String> clearMap = new HashMap<>();
					clearMap.put("fileTrgtKey", existingKey);
					clearMap.put("wbsPlanCodeId", stageCodeId);
					clearLevel1MapFields(clearMap);
					clearMap.put("creatId", safeUserId);
					clearMap.put("creatPgm", safePgmId);
					total += wb22Mapper.wbsLevel1Update(clearMap);
				}
			}
		}

		return total;
	}

	private int parsePositiveInt(Object val) {
		String s = toSafeStr(val);
		if (s.isEmpty()) {
			return 0;
		}
		try {
			return Integer.parseInt(s);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private String toSafeStr(Object val) {
		return val == null ? "" : String.valueOf(val).trim();
	}

	/**
	 * 주 대상 TASK 실적 등록/수정 직전 실시간 DB 상태 검증 (Final Pre-Check)
	 */
	private Map<String, Object> checkMainRsltsPreCondition(Map<String, String> paramMap, boolean isInsert) {
		String coCd = toSafeStr(paramMap.get("coCd"));
		if (coCd.isEmpty()) {
			coCd = toSafeStr(paramMap.get("coCd2_P"));
		}
		String salesCd = toSafeStr(paramMap.get("salesCd2_P"));
		String wbsPlanNo = toSafeStr(paramMap.get("wbsPlanNo2_P"));
		if (wbsPlanNo.isEmpty()) {
			wbsPlanNo = toSafeStr(paramMap.get("wbsRsltsNo"));
		}

		Map<String, String> chkParam = new HashMap<>();
		chkParam.put("coCd", coCd);
		chkParam.put("salesCd", salesCd);
		chkParam.put("wbsPlanNo", wbsPlanNo);
		chkParam.put("userId", toSafeStr(paramMap.get("userId")));

		Map<String, Object> mainPreCheck = wb22Mapper.selectWbsRsltsSyncPreCheck(chkParam);
		if (mainPreCheck == null) {
			throw new IllegalStateException("[" + salesCd + "] 대상 TASK 정보를 찾을 수 없습니다. 화면을 새로고침 후 다시 시도해 주세요.");
		}
		if ("Y".equals(toSafeStr(mainPreCheck.get("evlCloseYn")))) {
			throw new IllegalStateException("[" + salesCd + "] 과제가 평가 완료되어 실적을 저장할 수 없습니다.");
		}
		if (isInsert) {
			if (!toSafeStr(mainPreCheck.get("rsltsFileTrgtKey")).isEmpty()) {
				throw new IllegalStateException("[" + salesCd + "] 이미 실적이 등록된 TASK입니다. 화면을 새로고침 후 확인해 주세요.");
			}
		} else {
			if ("Y".equals(toSafeStr(mainPreCheck.get("rsltsCloseYn")))) {
				throw new IllegalStateException("[" + salesCd + "] 이미 실적이 확정되어 수정할 수 없습니다.");
			}
		}
		return mainPreCheck;
	}

	/**
	 * 동일 수주 내 동시 등록/수정 대상 설비 목록 파싱 및 실시간 DB 사전 검증 (Final Pre-Check)
	 */
	private List<Map<String, String>> validateAndPrepareSyncTargets(Map<String, String> paramMap, Map<String, Object> mainPreCheck, boolean allowUpdateExisting) {
		List<Map<String, String>> prepared = new ArrayList<>();
		String syncTargetJson = paramMap.get("syncTargetList");
		if (syncTargetJson == null || syncTargetJson.trim().isEmpty()) {
			return prepared;
		}

		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		Type listType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		List<Map<String, String>> rawList = gson.fromJson(syncTargetJson, listType);
		if (rawList == null || rawList.isEmpty()) {
			return prepared;
		}

		String coCd = toSafeStr(mainPreCheck.get("coCd"));
		String mainSalesCd = toSafeStr(mainPreCheck.get("salesCd"));
		String mainOrdrsNo = toSafeStr(mainPreCheck.get("ordrsNo"));
		String mainPlanCodeKind = toSafeStr(mainPreCheck.get("wbsPlanCodeKind"));
		String defaultMh = toSafeStr(paramMap.get("wbsRsltsMh")).replace(",", "");
		String reqUserId = toSafeStr(paramMap.get("userId"));

		Set<String> seenKeys = new HashSet<>();

		for (Map<String, String> item : rawList) {
			if (item == null) {
				continue;
			}
			String targetSalesCd = toSafeStr(item.get("salesCd"));
			String targetWbsPlanNo = toSafeStr(item.get("wbsPlanNo"));
			if (targetSalesCd.isEmpty() || targetWbsPlanNo.isEmpty()) {
				throw new IllegalStateException("동시 처리 대상 설비의 필수 식별값(Sales Code/계획번호)이 누락되었습니다.");
			}
			if (targetSalesCd.equals(mainSalesCd)) {
				continue;
			}
			String dedupKey = targetSalesCd + "|" + targetWbsPlanNo;
			if (!seenKeys.add(dedupKey)) {
				continue;
			}

			Map<String, String> chkParam = new HashMap<>();
			chkParam.put("coCd", coCd);
			chkParam.put("salesCd", targetSalesCd);
			chkParam.put("wbsPlanNo", targetWbsPlanNo);
			chkParam.put("userId", reqUserId);

			Map<String, Object> targetCheck = wb22Mapper.selectWbsRsltsSyncPreCheck(chkParam);
			if (targetCheck == null) {
				throw new IllegalStateException("[" + targetSalesCd + "] 해당 TASK 정보를 찾을 수 없습니다.");
			}
			if (!mainOrdrsNo.isEmpty() && !mainOrdrsNo.equals(toSafeStr(targetCheck.get("ordrsNo")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 동일 수주 소속 설비가 아니므로 동시 처리할 수 없습니다.");
			}
			if (!mainPlanCodeKind.equals(toSafeStr(targetCheck.get("wbsPlanCodeKind")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 동일 WBS 단계의 TASK가 아닙니다.");
			}
			if ("Y".equals(toSafeStr(targetCheck.get("evlCloseYn")))) {
				throw new IllegalStateException("[" + targetSalesCd + "] 과제가 평가 완료되어 실적을 동시 처리할 수 없습니다.");
			}

			String existingRsltsKey = toSafeStr(targetCheck.get("rsltsFileTrgtKey"));
			String syncAction = "I";
			if (existingRsltsKey.isEmpty()) {
				if (!"Y".equals(toSafeStr(targetCheck.get("sjCloseYn"))) || !"Y".equals(toSafeStr(targetCheck.get("planCloseYn")))) {
					throw new IllegalStateException("[" + targetSalesCd + "] 과제 또는 일정이 확정되지 않아 실적을 동시 등록할 수 없습니다.");
				}
			} else {
				if (!allowUpdateExisting) {
					throw new IllegalStateException("[" + targetSalesCd + "] 이미 실적이 등록되어 동시 등록할 수 없습니다.");
				}
				if ("Y".equals(toSafeStr(targetCheck.get("rsltsCloseYn")))) {
					throw new IllegalStateException("[" + targetSalesCd + "] 이미 실적이 확정되어 동시 수정할 수 없습니다.");
				}
				int otherApprCnt = 0;
				String apprCntStr = toSafeStr(targetCheck.get("otherApprCnt"));
				if (!apprCntStr.isEmpty()) {
					otherApprCnt = Integer.parseInt(apprCntStr);
				}
				if (otherApprCnt > 0) {
					throw new IllegalStateException("[" + targetSalesCd + "] 타인 결재가 진행 중이므로 동시 수정할 수 없습니다.");
				}
				syncAction = "U";
			}

			String targetMh = toSafeStr(item.get("wbsRsltsMh")).replace(",", "");
			if (targetMh.isEmpty()) {
				targetMh = defaultMh;
			}
			try {
				double mhVal = Double.parseDouble(targetMh);
				if (mhVal <= 0) {
					throw new IllegalStateException("[" + targetSalesCd + "] 투입공수는 0보다 커야 합니다.");
				}
			} catch (NumberFormatException e) {
				throw new IllegalStateException("[" + targetSalesCd + "] 투입공수 값이 올바르지 않습니다.");
			}

			String targetRsltsId = toSafeStr(targetCheck.get("wbsPlanMngId"));
			if (targetRsltsId.isEmpty()) {
				targetRsltsId = reqUserId;
			}

			Map<String, String> targetMap = new HashMap<>();
			targetMap.put("syncAction", syncAction);
			if ("U".equals(syncAction)) {
				targetMap.put("rsltsFileTrgtKey", existingRsltsKey);
			}
			targetMap.put("coCd", coCd);
			targetMap.put("salesCd2_P", targetSalesCd);
			targetMap.put("wbsRsltsNo", toSafeStr(targetCheck.get("wbsPlanNo")));
			targetMap.put("wbsPlanCodeKind2_P", toSafeStr(targetCheck.get("wbsPlanCodeKind")));
			targetMap.put("wbsPlanCodeId2_P", toSafeStr(targetCheck.get("wbsPlanCodeId")));
			targetMap.put("wbsRsltsId", targetRsltsId);
			targetMap.put("wbsRsltsRate", paramMap.get("wbsRsltsRate"));
			targetMap.put("wbsRsltsMh", targetMh);
			targetMap.put("wbsRsltsCnts", paramMap.get("wbsRsltsCnts"));
			targetMap.put("wbsRsltssDt", paramMap.get("wbsRsltssDt"));
			targetMap.put("wbsRsltseDt", paramMap.get("wbsRsltseDt"));
			targetMap.put("rsltsDaycnt", paramMap.get("rsltsDaycnt"));
			targetMap.put("userId", paramMap.get("userId"));
			targetMap.put("userNm", paramMap.get("userNm"));
			targetMap.put("pgmId", paramMap.get("pgmId"));
			prepared.add(targetMap);
		}

		return prepared;
	}

	/**
	 * 사전 검증 완료된 동일 수주 내 타 설비 TASK 실적 일괄 등록/수정 (신규 등록 시 WBSCODE03 도면관리 대장 자동 연동 포함)
	 */
	private int processSyncTargetRslts(Map<String, String> baseParamMap, List<Map<String, String>> preparedSyncTargets) {
		int syncResult = 0;
		int insCount = 0;
		int updCount = 0;
		for (Map<String, String> targetMap : preparedSyncTargets) {
			if ("U".equals(targetMap.get("syncAction"))) {
				syncResult += wb22Mapper.wbsRsltsUpdate(targetMap);
				updCount++;
			} else {
				int targetFileTrgtKey = wb22Mapper.selectWbsRstlsSeqNext(targetMap);
				targetMap.put("rsltsFileTrgtKey", Integer.toString(targetFileTrgtKey));
				syncResult += wb22Mapper.wbsRsltsInsert(targetMap);
				insCount++;

				// WBS Task실적 등록시 WBSCODE03(설계완료)이고 해당 SALES_CD 최초 실적이면 도면관리 대장 자동 등록
				int wbsPlanCodeKindCount = wb22Mapper.selectWbsPlanCodeKindCount(targetMap);
				if (wbsPlanCodeKindCount == 1 && "WBSCODE03".equals(targetMap.get("wbsPlanCodeKind2_P"))) {
					Map<String, String> salesCdMap = new HashMap<>();
					salesCdMap.put("salesCd", targetMap.get("salesCd2_P"));
					Map<String, Object> selectDrawDocItemInfo = dw02Mapper.selectDrawDocItemInfo(salesCdMap);
					if (selectDrawDocItemInfo != null) {
						Map<String, String> drawParam = new HashMap<>();
						drawParam.put("prdtGrp", (String) selectDrawDocItemInfo.get("prdtGrp"));
						drawParam.put("equipNm", (String) selectDrawDocItemInfo.get("equipNm"));
						drawParam.put("clntCd",  (String) selectDrawDocItemInfo.get("clntCd"));
						drawParam.put("clntNm",  (String) selectDrawDocItemInfo.get("clntNm"));
						drawParam.put("dwgNo", targetMap.get("salesCd2_P"));
						drawParam.put("salesCd", targetMap.get("salesCd2_P"));
						drawParam.put("dsgnEmpNm", targetMap.get("userNm"));
						drawParam.put("startDt", targetMap.get("wbsRsltssDt"));
						drawParam.put("remark", targetMap.get("wbsRsltsCnts"));
						drawParam.put("userId", targetMap.get("userId"));
						drawParam.put("pgmId", targetMap.get("pgmId"));
						syncResult += dw02Mapper.insertDrawItem(drawParam);
					}
				}
			}
		}
		baseParamMap.put("syncCount", String.valueOf(insCount + updCount));
		baseParamMap.put("syncInsertCount", String.valueOf(insCount));
		baseParamMap.put("syncUpdateCount", String.valueOf(updCount));
		return syncResult;
	}

	@Override
	public int wbsPlanChangeListCount(Map<String, String> paramMap) {
		return wb22Mapper.wbsPlanChangeListCount(paramMap);
	}

	@Override
	public List<Map<String, String>> wbsPlanChangeList(Map<String, String> paramMap) {
		return wb22Mapper.wbsPlanChangeList(paramMap);
	}
}
