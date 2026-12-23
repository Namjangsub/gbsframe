package com.dksys.biz.user.bm.bm14.service.impl;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.user.bm.bm14.mapper.BM14Mapper;
import com.dksys.biz.user.bm.bm05.mapper.BM05Mapper;
import com.dksys.biz.user.bm.bm14.service.BM14Svc;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

@Service
@Transactional(rollbackFor = Exception.class)
public class BM14SvcImpl implements BM14Svc {

	@Autowired
	BM14Mapper bm14Mapper;

	@Autowired
	BM05Mapper bm05Mapper;

	@Autowired
	BM14Svc bm14Svc;

	private List<Map<String, String>> allChildNodeInfos;

	@Override
	public List<Map<String, String>> selectBomTreeList(Map<String, String> paramMap) {
		return bm14Mapper.selectBomTreeList(paramMap);
	}

	@Override
	public List<Map<String, String>> selectBomlevelList(Map<String, String> paramMap) {
		return bm14Mapper.selectBomlevelList(paramMap);
	}

	@Override
	public List<Map<String, String>> selectBomAllLevelList(Map<String, String> paramMap) {
		return bm14Mapper.selectBomAllLevelList(paramMap);
	}

	@Override
	public Map<String, String> selectBomTreInfo(Map<String, String> paramMap) {
		return bm14Mapper.selectBomTreInfo(paramMap);
	}

	@Override
	public int checkBomId(Map<String, String> paramMap) {
		return bm14Mapper.checkBomId(paramMap);
	}

	// 삭제체크
	@Override
	public Map<String, String> deleteMatrbomChk(Map<String, String> paramMap) {
		return bm14Mapper.deleteMatrbomChk(paramMap);
	}

	@Override
	public int insertBomTree(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>(){}.getType();
		int result = 0;
		String fileTrgtKey = "";
		List<Map<String, String>> updateRowList = gsonDtl.fromJson(paramMap.get("updateRowArr"), dtlMap);
		if (updateRowList.size() > 0) {
				for (Map<String, String> dtl : updateRowList) {
					dtl.put("userId", paramMap.get("userId"));
					dtl.put("pgmId", paramMap.get("pgmId"));
					dtl.put("salesCd", paramMap.get("salesCd"));
					dtl.put("upperKey", paramMap.get("upperKey"));
					dtl.put("upperCd", paramMap.get("upperCd"));
					dtl.put("ordrsNo", paramMap.get("ordrsNo"));
					//      반복문에서는 각 맵(dtl)에 "userId"와 "pgmId"를 추가
					String updChk = dtl.get("updChk").toString();
					/* "dtaChk" 값을 확인하여
					 * "I"인 경우 bm14Mapper.insertPrjctDtl(dtl)을 호출하여  세부정보를 삽입하고,
					 * "U"인 경우 bm14Mapper.updatePrjctDtl(dtl)을 호출하여  세부정보를 업데이트하고,
					 * "D"인 경우 * bm14Mapper.deletePrjctDtl(dtl)을 호출하여  세부정보를 삭제.		 */
					if ("I".equals(updChk)) {
						//신규등록 키값 할당
						fileTrgtKey = Integer.toString(bm14Mapper.selectBomSeqNext(paramMap));
						dtl.put("fileTrgtKey", fileTrgtKey);
						result += bm14Mapper.insertBomTree(dtl);
					} else if ("U".equals(updChk)) {
						if (bm14Mapper.selectPchsBomCheck(dtl) == 0) {
							result += bm14Mapper.updateBom(dtl);
						} else {
							//error 구매BOM 작업완료 수정 불가
							throw new IllegalArgumentException("구매BOM 작업완료 수정 불가");
						}
					} else if ("D".equals(updChk)) {
						if (bm14Mapper.selectPchsBomCheck(dtl) == 0) {
							result += bm14Mapper.deleteBom(dtl);

							// SPARE PART 관련 처리
							if (paramMap.get("salesCd").equals(dtl.get("upperCd"))) { // 최상단 (salesCd)에서 해당 9000 삭제시
								bm14Mapper.allCancelSpareBom(dtl);
							} else if ("9000".equals(dtl.get("upperCd"))) { // 상위가 9000번일 경우
								Map<String,String> param = new HashMap<>();
								param.put("salesCd", dtl.get("salesCd"));
								param.put("coCd", dtl.get("coCd"));
								param.put("etcField3", "");
								param.put("upperCd", dtl.get("lowerCd"));
								bm14Mapper.cancelSpareBom(param);
							} else {	// 제일 아래 단계 일경우
								// 삭제 후 추천 SPARE 취소
								Map<String, String> selectSparePart = bm14Mapper.selectSparePart(dtl);
								if (selectSparePart != null) {
									Map<String,String> param = new HashMap<>();
									param.put("salesCd", dtl.get("salesCd"));
									param.put("coCd", dtl.get("coCd"));
									param.put("etcField3", "");
									param.put("lowerKey", selectSparePart.get("lowerKey"));
									bm14Mapper.recommendBom(param);
								}
							}
						} else {
							//error 구매BOM 작업완료 삭제 불가
							throw new IllegalArgumentException("구매BOM 작업완료 삭제 불가");
						}
					}
				}
		}
		return result;

	}

	@Override
	public int moveBom(List<Map<String, String>> paramList) {
		int result = 0;
		for(Map<String, String> paramMap : paramList) {
			result += bm14Mapper.moveBom(paramMap);
		}
		return result;
	}

	@Override
	public int deleteBom(Map<String, String> paramMap) {
		return bm14Mapper.deleteBom(paramMap);
	}

	@Override
	public int copyBomTree(List<Map<String, String>> paramList) {
		int result = 0;
		String fileTrgtKey = "";
		allChildNodeInfos = new ArrayList<>();

		for(Map<String, String> paramMap : paramList) {
			//신규등록 키값 할당
			fileTrgtKey = Integer.toString(bm14Mapper.selectBomSeqNext(paramMap));
			paramMap.put("fileTrgtKey", fileTrgtKey);
			if(paramMap.get("salesCdTo") == null || paramMap.get("salesCdTo").isEmpty()) {
				paramMap.put("salesCdTo", paramMap.get("salesCd"));
			}
			//트리 복사
			result += bm14Mapper.copyBomTree(paramMap);

			allChildNodeInfos = getAllChildNodeInfos(paramMap);
//			for(Map<String, String> NodeInfo : allChildNodeInfos) {
//			}

			/*{coCd=GUN, salesCd=23010-99TVFTE, salesCdTo=23010-99TVFTE,
			 * 복사하고자하는 대상 부모코드 : parentId=114, upperCd=2000, upperKey=114,
			 * 붙여넣기할 대상코드 하위코드 : childId=244, lowerCd=0050, lowerKey=244,
			 * 새로 생성할 키값 : fileTrgtKey=1630} --> 신규생성된 lowerKey값도 동일하게 처리함
			 *
			 * {coCd=GUN, salesCd=23010-99TVFTE, salesCdTo=23010-99TVFTE,
			 *  parentId=114, upperCd=2000, upperKey=114,
			 *  childId=244, lowerCd=0050, lowerKey=244,
			 *  fileTrgtKey=1633}
			 *
			 * {coCd=GUN, salesCd=23010-99TVFTE, salesCdTo=23010-99TVFTE,
			 *  parentId=114, upperCd=2000, upperKey=114,
			 *  childId=244, lowerCd=0050, lowerKey=244,
			 *  userId=jangsub.nam, pgmId=ZZ0101M01,
			 *  fileTrgtKey=1634}
			 */
		}
		return result;
	}

	@Override
	public List<Map<String, String>> getAllChildNodeInfos(Map<String, String> paramMap) {

		Map<String, String> param = new HashMap<>();
		List<Map<String, String>> nodeInfos = new ArrayList<>();

		int result = 0;
		String fileTrgtKey = "";
		/*
		 * 파라메테 체크 필요
		 * {upperCd=0050, coCd=GUN, salesCdTo=23010-99TVFTE, salesCd=23010-99TVFTE, upperKey=244}
		 */
		param.put("upperKey", paramMap.get("lowerKey"));
		param.put("upperCd", paramMap.get("lowerCd"));
		param.put("coCd", paramMap.get("coCd"));
		param.put("salesCd", paramMap.get("salesCd"));
		param.put("salesCdTo", paramMap.get("salesCdTo"));
		 System.out.println("변수 salesCdTo의 값: " + paramMap.get("salesCdTo"));
		List<Map<String, String>> topNodeInfo = bm14Mapper.selectBomlevelList(param);
	    if (topNodeInfo.size() > 0) {
		    for (Map<String, String> dtl : topNodeInfo) {

				fileTrgtKey = Integer.toString(bm14Mapper.selectBomSeqNext(param));
				dtl.put("FILE_TRGT_KEY", fileTrgtKey);
				dtl.put("UPPER_KEY", paramMap.get("fileTrgtKey") );
				dtl.put("upper_cd", paramMap.get("lowerCd") );
				dtl.put("SALES_CD_TO", paramMap.get("salesCdTo"));
				dtl.put("ORDRS_NO_TO", paramMap.get("ordrsNoTo"));
				dtl.put("CHANGE_YN", paramMap.get("changeYn"));
				dtl.put("USER_ID", paramMap.get("userId"));
				dtl.put("PGM_ID", paramMap.get("pgmId"));

				// 하위 노드의 도번 및 품번 정보 재계산 (상위 정보 상속)
				// changeYn == 'Y' : 도번 채번 + 분리 규칙을 한 번에 적용
				//  - lowerCd 끝이 R+숫자(예: 002R1, 005AR1) = unit+rev 형태이면
				//      DSGN_NO_TO = salesCdTo + "-" + 부모lowerCd + "-" + 현재lowerCd
				//      PART_NO_TO = 부모lowerCd
				//      UNIT_NO_TO = 현재lowerCd 에서 끝의 R\d+ 를 뺀 부분
				//      REV_NO_TO  = 현재lowerCd 끝의 R\d+
				//  - 아니면
				//      DSGN_NO_TO = salesCdTo + "-" + 현재lowerCd
				//      PART_NO_TO = 현재lowerCd, UNIT_NO_TO = "", REV_NO_TO = ""
				if ("Y".equals(paramMap.get("changeYn"))) {
					String _salesCd   = paramMap.get("salesCdTo") != null ? paramMap.get("salesCdTo") : "";
					String _targetLow = dtl.get("upperCd") != null ? dtl.get("upperCd") : "";
					String _nodeLow   = dtl.get("lowerCd") != null ? dtl.get("lowerCd") : "";

					// _nodeLow 가 unitNo(+optional revNo) 형태인지 판정
					// unitNo : 3자리 숫자 + 선택적 알파벳 1자  (예: 001, 002, 001B, 005A)
					// revNo  : 끝에 R+숫자                  (예: R1)
					// 매치되면 부모lowerCd 가 partNo, 아니면 _nodeLow 자체가 partNo
					String newDsgnNo, partNo, unitNo, revNo;
					java.util.regex.Matcher m = java.util.regex.Pattern
							.compile("^(\\d{3}[A-Za-z]?)(R\\d+)?$").matcher(_nodeLow);
					if (m.matches()) {
						newDsgnNo = _salesCd + "-" + _targetLow + "-" + _nodeLow;
						partNo    = _targetLow;
						unitNo    = m.group(1);
						revNo     = m.group(2) != null ? m.group(2) : "";
					} else {
						newDsgnNo = _salesCd + "-" + _nodeLow;
						partNo    = _nodeLow;
						unitNo    = "";
						revNo     = "";
					}

					dtl.put("DSGN_NO_TO", newDsgnNo);
					dtl.put("PART_NO_TO", partNo);
					dtl.put("UNIT_NO_TO", unitNo);
					dtl.put("REV_NO_TO",  revNo);
				} else { //도면번호 변경하지 않음
					dtl.put("DSGN_NO_TO", dtl.get("dsgnNo"));
					dtl.put("PART_NO_TO", "");
					dtl.put("UNIT_NO_TO", "");
					dtl.put("REV_NO_TO", "");
				}

				//lowerKey를 가지고 fileTrgtKey로 추가하는 작업
				result += bm14Mapper.copyBomTree(dtl);

				// 재귀적으로 자식 노드들의 정보 가져오기
				dtl.put("PARENT_ID",  fileTrgtKey);
				List<Map<String, String>> grandChildNodeInfos = getAllChildNodeInfos(dtl);
			}
	    }

        return nodeInfos;
    }

	private Map<String, String> dsgnNoSeparation(String str) {
		// ex)
		// 23010-99TVFTE-1000              => partNo=1000   , unitNo=''    , revNo=''
		// 26005-02WFMHL-MESHBELT-001      => partNo=MESHBELT, unitNo='001', revNo=''
		// 25211-18HMCUP-2100-002          => partNo=2100   , unitNo='002' , revNo=''
		// 24073-01NVFIP-2221-001B         => partNo=2221   , unitNo='001B', revNo=''
		// 25147-04HANDT-1104A-002R1       => partNo=1104A  , unitNo='002' , revNo='R1'
		// 25147-04HANDT-1104A-005AR1      => partNo=1104A  , unitNo='005A', revNo='R1'
		// 25135-01FFNUP-9000-001(KCs ...) => partNo=9000   , unitNo='001' , revNo=''
		Map<String, String> result = new HashMap<>();
		result.put("parts", "");
		result.put("unitNo", "");
		result.put("revNo", "");
		if (str == null || str.trim().isEmpty()) return result;

		// 끝부분 괄호 주석 제거: "9000-001(KCs name plate)" -> "9000-001"
		String s = str.trim().replaceAll("\\(.*?\\)\\s*$", "").trim();

		String[] rawParts = s.split("-");
		List<String> working = new ArrayList<>();
		for (String p : rawParts) working.add(p.trim());

		String revNo = "";
		// 마지막 segment 자체가 R+숫자 형태면 revNo (대시로 분리된 형태)
		if (!working.isEmpty() && working.get(working.size() - 1).matches("R\\d+")) {
			revNo = working.remove(working.size() - 1);
		}

		// salesCd 2개 segment(0,1) 이후: index 2 = partNo, index 3 = unitNo(+revNo)
		String partNo = "";
		String unitNo = "";
		if (working.size() > 2) {
			partNo = working.get(2);
			if (working.size() > 3) {
				String tail = working.get(3);
				// tail 끝의 R+숫자가 붙어있는 형태(002R1, 005AR1 등) 분리
				java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*?)(R\\d+)$").matcher(tail);
				if (m.matches()) {
					unitNo = m.group(1);
					if (revNo.isEmpty()) revNo = m.group(2);
				} else {
					unitNo = tail;
				}
			}
		}

		result.put("parts", partNo);
		result.put("unitNo", unitNo);
		result.put("revNo", revNo);
		return result;
	}

	@Override
	public int checkBomInfo(Map<String, String> paramMap) {
		return bm14Mapper.checkBomInfo(paramMap);
	}


	@Override
	public int copyBomRootSalesCdTree(Map<String, String> paramMap) {
		int result = 1;
		String fileTrgtKey = "";
		allChildNodeInfos = new ArrayList<>();

		//프론트엔드에서 넘어오는 값
		// 회사코드          : coCd
		// SalseCd    : salesCd  <--원본 SalseCd
		// 복사 SalseCd : salesCdTo
		//-----------------------------------------------------------------
		//타겟 SalesCode의 관련 정보 DB에서 fileTrgtKey 키값을 읽어서 파라미터에 저장
		Map<String, String> paramMapTarget = new HashMap<>(paramMap);
		paramMapTarget.put("salesCd", paramMap.get("salesCdTo") );
		Map<String, String> rootInfo = bm14Mapper.selectBomRootSalesCdTree(paramMapTarget);
		paramMap.put("fileTrgtKey", rootInfo.get("fileTrgtKey") );
		paramMap.put("upperCd", rootInfo.get("lowerCd") );
		paramMap.put("upperKey", rootInfo.get("lowerKey") );

		//타겟 SalesCode의 관련 정보 DB에서 읽어서 파라미터에 저장
		rootInfo = bm14Mapper.selectBomRootSalesCdTree(paramMap);
		paramMap.put("lowerCd", rootInfo.get("lowerCd") );
		paramMap.put("lowerKey", rootInfo.get("lowerKey") );

		//자식노드 재귀호출을 통한 복사작업 수행함
		allChildNodeInfos = getAllChildNodeInfos(paramMap);
//		for(Map<String, String> NodeInfo : allChildNodeInfos) {
//			allChildNodeInfos 함수내에서 트랜잭션 처리하므로 여기서는 패스함
//		}

		/*
		 * {coCd=GUN, salesCd=23010-99TVFTE, parentId=114, upperCd=2000, upperKey=114, childId=129, lowerCd=4200, lowerKey=129, fileTrgtKey=216}
		 *
		 */
		return result;
	}


	@Override
	public List<Map<String, String>> selectBomAllLevelTempList(Map<String, String> paramMap) {
		return bm14Mapper.selectBomAllLevelTempList(paramMap);
	}

	@Override
	public String insertTempBom(Map<String, String> paramMap) {
		String result = null;
		Gson gsonDtl = new GsonBuilder().disableHtmlEscaping().create();
		Type dtlMap = new TypeToken<ArrayList<Map<String, String>>>(){}.getType();

		List<Map<String, String>> bomList = gsonDtl.fromJson(paramMap.get("bomArr"), dtlMap);
		List<Map<String, String>> validBomList = new ArrayList<>();
		if (bomList != null) {
			for (Map<String, String> row : bomList) {
				if (row == null) continue;
				String salesCd = row.get("salesCd");
				if (salesCd == null || salesCd.matches("[\\s\\p{Z}\\u200B\\uFEFF]*")) {
					continue;
				}
				validBomList.add(row);
			}
		}
		if (validBomList.isEmpty()) {
			throw new IllegalArgumentException("업로드할 BOM 자료가 없습니다.");
		}
		paramMap.put("salesCd", uploadText(validBomList.get(0).get("salesCd")));
		validateUploadBom(validBomList, paramMap, false);
		if (paramMap.containsKey("validationRows")) {
			bm14Mapper.deleteTempBom(paramMap);
			return paramMap.get("salesCd");
		}
	    for (Map<String, String> dtl : validBomList) {
	    	//재조회시 salesCd 획득을 위한 것
	    	dtl.put("coCd", paramMap.get("coCd"));
	    	dtl.put("userId", paramMap.get("userId"));
	    	dtl.put("pgmId", paramMap.get("pgmId"));

	    	if (result == null || result.isEmpty()) {
	    		result = dtl.get("salesCd");
	    		//넣기 전 기존 데이터 삭제
	    		bm14Mapper.deleteTempBom(dtl);
	    	}

	    	bm14Mapper.insertTempBom(dtl);
	    }

	    paramMap.put("salesCd", result);
	    bm14Mapper.callCheckTempBom(paramMap);
		if (!"N".equals(paramMap.get("errMsg"))) {
			for (Map<String, String> row : validBomList) {
				row.put("excelUseYn", "N");
				row.put("excelCheckResult", "BOM 검증 처리 실패: " + paramMap.get("errMsg"));
			}
			paramMap.put("validationRows", new Gson().toJson(validBomList));
			throw new IllegalArgumentException("BOM 업로드 검증 실패: " + paramMap.get("errMsg"));
		}

		return result;
	}

	@Override
	public Map<String, String> callDraftTempBom(Map<String, String> paramMap) {
		List<Map<String, String>> rows = bm14Mapper.selectBomUploadTempList(paramMap);
		if (rows.isEmpty()) throw new IllegalArgumentException("적용할 BOM 자료가 없습니다. 다시 업로드해 주세요.");
		for (Map<String, String> row : rows) {
			if (!"Y".equals(row.get("excelUseYn"))) {
				throw new IllegalArgumentException("적용할 수 없는 항목이 있습니다: " + row.get("dsgnNo") + " " + row.get("excelCheckResult"));
			}
		}
		validateUploadBom(rows, paramMap, true);
		bm14Mapper.callDraftTempBom(paramMap);
		return paramMap;
	}

	// P02와 같은 형번 검색 규칙을 사용하며, 적용 직전에도 구매BOM/자재 상태를 재확인한다.
	private void validateUploadBom(List<Map<String, String>> rows, Map<String, String> param, boolean applying) {
		Pattern purchase = Pattern.compile("\\b(5\\d{2}|6\\d{2}|7\\d{2}|8\\d{2})\\w*\\b");
		Pattern assembly = Pattern.compile("\\b(?:5\\d{3}|6\\d{3}|7\\d{3}|8\\d{3})(?:[A-Za-z\\d]+)?\\b");
		List<Map<String, String>> existing = bm14Mapper.selectBomUploadExistingList(param);
		Map<String, Map<String, String>> drawings = new HashMap<>();
		Map<String, String> siblingCodes = new HashMap<>();
		for (Map<String, String> row : existing) {
			drawings.put(uploadText(row.get("dsgnNo")), row);
			siblingCodes.put(uploadText(row.get("parentDsgnNo")) + "\t" + uploadText(row.get("lowerCd")), uploadText(row.get("dsgnNo")));
		}
		// 솔코 짧은 상위코드(예: 1000, 1100, 1210)를 부모 도번(예: 26073-01NVFUP-1200-1210)으로 자동 정규화
		// (기존 전체 도번 상위코드 양식도 그대로 호환 유지)
		Map<Integer, String> parentResolveErrors = new HashMap<>();
		if (!applying) {
			normalizeUploadParentCodes(rows, existing, uploadText(param.get("salesCd")), parentResolveErrors);
		}
		Set<String> codes = new HashSet<>();
		Set<String> uploadedDrawings = new HashSet<>();
		for (int rowIdx = 0; rowIdx < rows.size(); rowIdx++) {
			Map<String, String> row = rows.get(rowIdx);
			row.put("excelUseYn", "Y");
			row.put("excelCheckResult", "검증완료");
			try {
			if (parentResolveErrors.containsKey(rowIdx)) {
				throw new IllegalArgumentException(parentResolveErrors.get(rowIdx));
			}
			String salesCd = uploadText(row.get("salesCd"));
			String parent = uploadText(row.get(applying ? "parentDsgnNo" : "upperCd"));
			String lowerCd = uploadText(row.get("lowerCd"));
			String drawing = uploadText(row.get("dsgnNo"));
			String part = applying && !uploadText(row.get("partNo")).isEmpty() ? uploadText(row.get("partNo")) : lowerCd;
			if (!salesCd.equals(uploadText(param.get("salesCd")))) throw new IllegalArgumentException("한 번에 하나의 Sales Code만 업로드할 수 있습니다.");
			if (parent.isEmpty() || lowerCd.isEmpty() || drawing.isEmpty()) throw new IllegalArgumentException("상위코드·하위코드·도면번호를 입력해 주세요: " + drawing);
			if ("#".equals(parent) || drawing.equals(salesCd)) throw new IllegalArgumentException("최상위 BOM은 자동 반영됩니다. 엑셀에서 최상위 행을 제외해 주세요.");
			String sibling = parent + "\t" + lowerCd;
			if (!codes.add(sibling)) throw new IllegalArgumentException("같은 부모 아래 하위코드가 중복됩니다: " + parent + " / " + lowerCd);
			if (!uploadedDrawings.add(drawing)) throw new IllegalArgumentException("도면번호가 중복됩니다: " + drawing);
			if (siblingCodes.containsKey(sibling) && !drawing.equals(siblingCodes.get(sibling))) throw new IllegalArgumentException("기존 BOM과 하위코드가 중복됩니다: " + parent + " / " + lowerCd);
			for (String code : new String[]{drawing, parent}) {
				Map<String, String> found = drawings.get(code);
				if (found != null && Double.parseDouble(String.valueOf(found.get("pchsBomCnt"))) > 0) throw new IllegalArgumentException("구매BOM 작성 완료 항목은 수정하거나 하위 항목을 추가할 수 없습니다: " + code);
			}
			if (!assembly.matcher(part).find() && purchase.matcher(part).find()) {
				String model = uploadText(row.get("matrMno"));
				if (model.isEmpty()) throw new IllegalArgumentException(part + "번 형번/규격 없음");
				Map<String, String> query = new HashMap<>();
				query.put("matrMno", model);
				List<Map<String, String>> materials = bm05Mapper.BOM_selectMatrMnoList(query);
				if (materials.isEmpty()) throw new IllegalArgumentException(part + "번 형번/규격 없음: " + model);
				if (materials.size() == 1) {
					Map<String, String> material = materials.get(0);
					if (applying && (!uploadText(material.get("matrCd")).equals(uploadText(row.get("matrCd"))) || !uploadText(material.get("matrSpec")).equals(model))) throw new IllegalArgumentException("자재정보가 변경되었습니다. 다시 업로드해 주세요: " + drawing);
					row.put("matrCd", material.get("matrCd"));
					row.put("matrMno", material.get("matrSpec"));
				} else if (materials.stream().noneMatch(m -> uploadText(m.get("matrCd")).equals(uploadText(row.get("matrCd"))))) {
					throw new IllegalArgumentException(part + "번 자재 2개 이상 중복: 조회된 자재코드를 지정해 주세요.");
				}
			}
			if (!applying) {
				row.put("salesCd", salesCd);
				row.put("upperCd", parent);
				row.put("lowerCd", lowerCd);
				row.put("dsgnNo", drawing);
			}
			} catch (IllegalArgumentException e) {
				row.put("excelUseYn", "N");
				row.put("excelCheckResult", e.getMessage());
			}
		}
		// 중복은 뒤쪽 행뿐 아니라 해당되는 모든 행에 표시한다.
		Map<String, Integer> codeCounts = new HashMap<>();
		Map<String, Integer> drawingCounts = new HashMap<>();
		for (Map<String, String> row : rows) {
			String key = uploadText(row.get(applying ? "parentDsgnNo" : "upperCd")) + "\t" + uploadText(row.get("lowerCd"));
			codeCounts.put(key, codeCounts.getOrDefault(key, 0) + 1);
			String drawing = uploadText(row.get("dsgnNo"));
			drawingCounts.put(drawing, drawingCounts.getOrDefault(drawing, 0) + 1);
		}
		for (Map<String, String> row : rows) {
			String key = uploadText(row.get(applying ? "parentDsgnNo" : "upperCd")) + "\t" + uploadText(row.get("lowerCd"));
			String duplicate = codeCounts.get(key) > 1 ? "같은 부모 아래 하위코드 중복" : drawingCounts.get(uploadText(row.get("dsgnNo"))) > 1 ? "도면번호 중복" : "";
			if (!duplicate.isEmpty()) {
				String message = "N".equals(row.get("excelUseYn")) ? row.get("excelCheckResult") + " / " : "";
				row.put("excelUseYn", "N");
				row.put("excelCheckResult", message + duplicate);
			}
		}
		if (rows.stream().anyMatch(row -> "N".equals(row.get("excelUseYn")))) {
			param.put("validationRows", new Gson().toJson(rows));
			if (applying) throw new IllegalArgumentException("적용할 수 없는 항목이 있습니다. 확인내용을 확인해 주세요.");
		}
	}

	/**
	 * 솔코 BOM 엑셀 양식의 짧은 상위코드(1000, 1100, 1200, 1210 등)를
	 * ERP 프로시저(SP_BM14M01_TMP_I)가 인식하는 부모 도번(DSGN_NO)으로 자동 변환한다.
	 * - 기존 전체 도번이 상위코드에 들어온 경우에도 그대로 유지하여 100% 하위 호환.
	 * - 하위 어셈블리 부분 추출 시(상위코드=salesCd, 도번=salesCd-상위-하위) 기존 DB 또는 엑셀에
	 *   중간 상위 노드가 존재하면 해당 부모 도번으로 자동 연결한다.
	 */
	private void normalizeUploadParentCodes(List<Map<String, String>> rows,
			List<Map<String, String>> existing, String targetSalesCd,
			Map<Integer, String> resolveErrors) {
		Set<String> allDsgnNos = new HashSet<>();
		if (!targetSalesCd.isEmpty()) {
			allDsgnNos.add(targetSalesCd);
		}
		Map<String, LinkedHashSet<String>> assemblyByLower = new HashMap<>();
		Map<String, LinkedHashSet<String>> allByLower = new HashMap<>();

		// 업로드 행 우선 등록 후 기존 DB 행 병합
		for (Map<String, String> row : rows) {
			String dsgnNo = uploadText(row.get("dsgnNo"));
			String lowerCd = uploadText(row.get("lowerCd"));
			String matrYn = uploadText(row.get("matrYn"));
			if (!dsgnNo.isEmpty()) {
				allDsgnNos.add(dsgnNo);
				if (!lowerCd.isEmpty()) {
					allByLower.computeIfAbsent(lowerCd, k -> new LinkedHashSet<>()).add(dsgnNo);
					if (!"Y".equalsIgnoreCase(matrYn)) {
						assemblyByLower.computeIfAbsent(lowerCd, k -> new LinkedHashSet<>()).add(dsgnNo);
					}
				}
			}
		}
		for (Map<String, String> row : existing) {
			String dsgnNo = uploadText(row.get("dsgnNo"));
			String lowerCd = uploadText(row.get("lowerCd"));
			String matrYn = uploadText(row.get("matrYn"));
			if (!dsgnNo.isEmpty()) {
				allDsgnNos.add(dsgnNo);
				if (!lowerCd.isEmpty()) {
					allByLower.computeIfAbsent(lowerCd, k -> new LinkedHashSet<>()).add(dsgnNo);
					if (!"Y".equalsIgnoreCase(matrYn)) {
						assemblyByLower.computeIfAbsent(lowerCd, k -> new LinkedHashSet<>()).add(dsgnNo);
					}
				}
			}
		}

		for (int i = 0; i < rows.size(); i++) {
			Map<String, String> row = rows.get(i);
			String rowSalesCd = uploadText(row.get("salesCd"));
			String salesCd = rowSalesCd.isEmpty() ? targetSalesCd : rowSalesCd;
			String rawUpper = uploadText(row.get("upperCd"));
			String lowerCd = uploadText(row.get("lowerCd"));
			String drawing = uploadText(row.get("dsgnNo"));

			if (rawUpper.isEmpty() || "#".equals(rawUpper)) {
				continue;
			}

			// 1) 상위코드가 salesCd인 경우:
			//    도번이 "salesCd-중간상위-하위코드" 형태(예: 26078-01NVFUP-1000-1200)이고
			//    해당 중간상위(1000)가 업로드/기존DB에 존재하면 그 부모 도번으로 연결
			if (rawUpper.equals(salesCd)) {
				if (!salesCd.isEmpty() && !lowerCd.isEmpty()
						&& drawing.startsWith(salesCd + "-") && drawing.endsWith("-" + lowerCd)) {
					int midStart = salesCd.length() + 1;
					int midEnd = drawing.length() - lowerCd.length() - 1;
					if (midEnd > midStart) {
						String midParent = drawing.substring(midStart, midEnd);
						String resolvedMid = resolveShortParent(midParent, drawing, rows, i, assemblyByLower, allByLower);
						if (resolvedMid != null) {
							row.put("upperCd", resolvedMid);
						}
					}
				}
				continue;
			}

			// 2) 이미 전체 도번이 상위코드에 들어온 경우 (기존 ERP 양식) -> 그대로 유지
			if (allDsgnNos.contains(rawUpper)) {
				continue;
			}

			// 3) 솔코 짧은 상위코드(1000, 1100, 1200, 1210 등) -> 부모 도번으로 변환
			String resolved = resolveShortParent(rawUpper, drawing, rows, i, assemblyByLower, allByLower);
			if (resolved != null) {
				row.put("upperCd", resolved);
			} else if (!salesCd.isEmpty() && allDsgnNos.contains(salesCd + "-" + rawUpper)) {
				row.put("upperCd", salesCd + "-" + rawUpper);
			} else {
				LinkedHashSet<String> dup = assemblyByLower.get(rawUpper);
				if (dup != null && dup.size() > 1) {
					resolveErrors.put(i, "상위코드가 여러 도번과 중복되어 부모를 특정할 수 없습니다: " + rawUpper);
				}
			}
		}
	}

	private String resolveShortParent(String shortUpper, String childDrawing,
			List<Map<String, String>> rows, int currentIdx,
			Map<String, LinkedHashSet<String>> assemblyByLower,
			Map<String, LinkedHashSet<String>> allByLower) {
		LinkedHashSet<String> candidates = assemblyByLower.get(shortUpper);
		if (candidates == null || candidates.isEmpty()) {
			candidates = allByLower.get(shortUpper);
		}
		if (candidates == null || candidates.isEmpty()) {
			return null;
		}
		if (candidates.size() == 1) {
			return candidates.iterator().next();
		}
		// 복수 후보가 있는 경우 1) 도번 접두사 일치 우선
		String prefixMatch = null;
		int prefixCount = 0;
		for (String cand : candidates) {
			if (childDrawing.startsWith(cand + "-")) {
				prefixMatch = cand;
				prefixCount++;
			}
		}
		if (prefixCount == 1) {
			return prefixMatch;
		}
		// 2) 엑셀 상에서 바로 위쪽에 등장한 동일 하위코드 어셈블리 행 우선
		for (int j = currentIdx - 1; j >= 0; j--) {
			Map<String, String> prev = rows.get(j);
			if (shortUpper.equals(uploadText(prev.get("lowerCd")))
					&& !"Y".equalsIgnoreCase(uploadText(prev.get("matrYn")))) {
				String prevDsgn = uploadText(prev.get("dsgnNo"));
				if (!prevDsgn.isEmpty()) {
					return prevDsgn;
				}
			}
		}
		return null;
	}

	private String uploadText(String value) {
		return value == null ? "" : value.replaceAll("^[\\s\\p{Z}\\u200B\\uFEFF]+|[\\s\\p{Z}\\u200B\\uFEFF]+$", "");
	}

	@Override
	public List<Map<String, String>> selectBomAllEnterList(Map<String, String> paramMap) {
		return bm14Mapper.selectBomAllEnterList(paramMap);
	}

	@Override
	public int selectBomAllEnterListCount(Map<String, String> paramMap) {
		return bm14Mapper.selectBomAllEnterListCount(paramMap);
	}

	@Override
	public int confirmBom(Map<String, String> paramMap) {
		return bm14Mapper.confirmBom(paramMap);
	}

	@Override
	public int recommendBom(Map<String, String> paramMap) {
		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		Type mapList = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		int result = 0;
		String fileTrgtKey = "";

		List<Map<String, String>> listArr = gson.fromJson(paramMap.get("recommendArr"), mapList);
		if (listArr != null && listArr.size() > 0 ) {
			int i = 0;
			for (Map<String, String> listArrMap : listArr) {
				try {

					result = bm14Mapper.recommendBom(listArrMap);

					Map<String, String> updateRow = bm14Mapper.selectBomInfo(listArrMap);				// 추천 Spare Part가 된 row 정보
					Map<String, String> selectSpareInfo = bm14Mapper.selectSpareInfo(listArrMap);		// 해당 SalesCd의 기존 Spare Part(9000) 정보 조회

					if ("SPARE".equals(listArrMap.get("etcField3"))) {	// 추천 spare part 지정시
						if (selectSpareInfo != null) {
							Map<String,String> param = new HashMap<>();
							param.put("coCd", listArrMap.get("coCd"));
							param.put("salesCd", listArrMap.get("salesCd"));
							param.put("upperCd", selectSpareInfo.get("lowerCd"));
							param.put("lowerCd", updateRow.get("upperCd"));
							Map<String, String> selectSparePart = bm14Mapper.selectSparePart(param);

							if (selectSparePart == null) {
								fileTrgtKey = Integer.toString(bm14Mapper.selectBomSeqNext(listArrMap));
								String upperKey = selectSpareInfo.get("lowerKey");
								String dsgnNo = listArrMap.get("salesCd") + "-" + updateRow.get("upperCd");

								Map<String, String> parentParam = new HashMap<>();
								parentParam.put("fileTrgtKey", String.valueOf(updateRow.get("upperKey")));
								Map<String, String> parentRow = bm14Mapper.selectBomInfo(parentParam);

								Map<String,String> param1 = new HashMap<>();
								if (parentRow != null) {
									param1.putAll(parentRow);
								} else {
									param1.putAll(updateRow);
								}
								param1.put("upperKey", upperKey);
								param1.put("userId", listArrMap.get("userId"));
								param1.put("pgmId", listArrMap.get("pgmId"));
								param1.put("upperKey", upperKey);
								param1.put("fileTrgtKey", fileTrgtKey);
								param1.put("upperCd", "9000");
								param1.put("lowerCd", updateRow.get("upperCd"));
								param1.put("dsgnNo", dsgnNo);
								param1.put("unitNo", "");
								param1.put("etcField3", "");
								param1.put("matrSpec", "");
								result += bm14Mapper.insertBomTree(param1);	// 9000 하위에 추천 spare part 추가

								Map<String, String> dtlMap = new HashMap<>();
								String fileTrgtKey2 = Integer.toString(bm14Mapper.selectBomSeqNext(listArrMap));
								dtlMap.putAll(updateRow);
								dtlMap.put("upperKey", fileTrgtKey);
								dtlMap.put("fileTrgtKey", fileTrgtKey2);
								dtlMap.put("userId", listArrMap.get("userId"));
								dtlMap.put("pgmId", listArrMap.get("pgmId"));
								dtlMap.put("etcField3", "");
								result += bm14Mapper.insertBomTree(dtlMap);	// 추천 spare part의 상세정보 추가
							} else {
								Map<String, String> dtlMap2 = new HashMap<>();
								String fileTrgtKey2 = Integer.toString(bm14Mapper.selectBomSeqNext(listArrMap));
								dtlMap2.putAll(updateRow);
								dtlMap2.put("upperKey", selectSparePart.get("lowerKey"));
								dtlMap2.put("fileTrgtKey", fileTrgtKey2);
								dtlMap2.put("userId", listArrMap.get("userId"));
								dtlMap2.put("pgmId", listArrMap.get("pgmId"));
								dtlMap2.put("etcField3", "");
								result += bm14Mapper.insertBomTree(dtlMap2);
							}
						} else {
							Map<String, String> insertMap = new HashMap<>();
							String fileTrgtKey3 = Integer.toString(bm14Mapper.selectBomSeqNext(listArrMap));
							insertMap.put("coCd", listArrMap.get("coCd"));
							insertMap.put("salesCd", listArrMap.get("salesCd"));
							insertMap.put("upperKey", listArrMap.get("parentId"));
							insertMap.put("fileTrgtKey", fileTrgtKey3);
							insertMap.put("upperCd", listArrMap.get("salesCd"));
							insertMap.put("lowerCd", "9000");
							insertMap.put("dsgnNo", listArrMap.get("salesCd") + "-9000");
							insertMap.put("partNo", listArrMap.get("salesCd"));
							insertMap.put("unitNo", "9000");
							insertMap.put("matrNm", "SPARE PART");
							insertMap.put("matrRmk", "SPARE PART");
							insertMap.put("avlbStrtDt", "");
							insertMap.put("useYn", "Y");
							insertMap.put("matr", "N");
							insertMap.put("userId", listArrMap.get("userId"));
							insertMap.put("pgmId", listArrMap.get("pgmId"));
							insertMap.put("ordrsNo", listArrMap.get("salesCd").split("-")[0]);
							result += bm14Mapper.insertBomTree(insertMap);	// salesCd 아래에 SPARE PART(9000) 추가

							Map<String, String> selectSpareInfo2 = bm14Mapper.selectSpareInfo(listArrMap);		// 해당 SalesCd의 기존 Spare Part(9000) 정보 조회
							fileTrgtKey = Integer.toString(bm14Mapper.selectBomSeqNext(listArrMap));
							String upperKey = selectSpareInfo2.get("lowerKey");
							String dsgnNo = listArrMap.get("salesCd") + "-" + updateRow.get("upperCd");

							Map<String, String> parentParam = new HashMap<>();
							parentParam.put("fileTrgtKey", String.valueOf(updateRow.get("upperKey")));
							Map<String, String> parentRow = bm14Mapper.selectBomInfo(parentParam);

							Map<String,String> param1 = new HashMap<>();
							if (parentRow != null) {
								param1.putAll(parentRow);
							} else {
								param1.putAll(updateRow);
							}
							param1.put("upperKey", upperKey);
							param1.put("userId", listArrMap.get("userId"));
							param1.put("pgmId", listArrMap.get("pgmId"));
							param1.put("upperKey", upperKey);
							param1.put("fileTrgtKey", fileTrgtKey);
							param1.put("upperCd", "9000");
							param1.put("lowerCd", updateRow.get("upperCd"));
							param1.put("dsgnNo", dsgnNo);
							param1.put("unitNo", "");
							param1.put("etcField3", "");
							param1.put("matrSpec", "");
							result += bm14Mapper.insertBomTree(param1);

							Map<String, String> dtlMap = new HashMap<>();
							String fileTrgtKey2 = Integer.toString(bm14Mapper.selectBomSeqNext(listArrMap));
							dtlMap.putAll(updateRow);
							dtlMap.put("upperKey", fileTrgtKey);
							dtlMap.put("fileTrgtKey", fileTrgtKey2);
							dtlMap.put("userId", listArrMap.get("userId"));
							dtlMap.put("pgmId", listArrMap.get("pgmId"));
							dtlMap.put("etcField3", "");
							result += bm14Mapper.insertBomTree(dtlMap);
						}
					} else if ("".equals(listArrMap.get("etcField3"))) {		// 추천 spare part 취소시
						Map<String, String> partMap = new HashMap<>(listArrMap);
						partMap.put("upperCd", "9000");
						partMap.put("lowerCd", updateRow.get("upperCd"));
						Map<String, String> selectSparePart = bm14Mapper.selectSparePart(partMap);	// 9000폴더 정보 조회
						Map<String, String> deletMap = new HashMap<>();
						deletMap.put("coCd", listArrMap.get("coCd"));
						deletMap.put("salesCd", listArrMap.get("salesCd"));
						deletMap.put("upperKey", selectSparePart.get("lowerKey"));
						deletMap.put("upperCd", updateRow.get("upperCd"));
						deletMap.put("lowerCd", updateRow.get("lowerCd"));
						int deleteCancelSpareDtl = bm14Mapper.deleteCancelSpareDtl(deletMap);	// 9000폴더 하위의 추천 spare part 삭제

						Map<String, String> selectSparePartDtl = bm14Mapper.selectSparePartDtl(deletMap);	// 9000폴더 하위의 추천 spare part 상세정보 조회
						if (selectSparePartDtl == null || selectSparePartDtl.isEmpty()) {
							deletMap.put("upperKey", selectSpareInfo.get("lowerKey"));
							deletMap.put("upperCd", "9000");
							deletMap.put("lowerCd", updateRow.get("upperCd"));
							bm14Mapper.deleteCancelSpareDtl(deletMap);
						}
					}
					i++;
				} catch (Exception e) {
					System.out.println("error2"+e.getMessage());
				}
			}
		}

		return result;
	}

}
