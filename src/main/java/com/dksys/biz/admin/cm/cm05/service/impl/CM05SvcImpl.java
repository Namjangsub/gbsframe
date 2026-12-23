package com.dksys.biz.admin.cm.cm05.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.dksys.biz.admin.cm.cm05.mapper.CM05Mapper;
import com.dksys.biz.admin.cm.cm05.service.CM05Svc;
import com.dksys.biz.config.CamelMap;

@Service
public class CM05SvcImpl implements CM05Svc {

    @Autowired
    CM05Mapper cm05Mapper;

    @Override
	public int selectCodeCount(Map<String, String> param) {
		return cm05Mapper.selectCodeCount(param);
	}

	@Override
	public List<Map<String, String>> selectCodeList(Map<String, String> param) {
		return cm05Mapper.selectCodeList(param);
	}

    @Override
	public int selectPdskCodeCount(Map<String, String> param) {
		return cm05Mapper.selectPdskCodeCount(param);
	}

	@Override
	public List<Map<String, String>> selectPdskCodeList(Map<String, String> param) {
		return cm05Mapper.selectPdskCodeList(param);
	}

	@Override
	public List<Map<String, String>> selectChildCodeList(Map<String, String> param) {
		List<Map<String, String>> resultList = cm05Mapper.selectChildCodeList(param);
		if (isSpecrtsRequest(param)) {
			filterSpecrtsActiveUsers(resultList);
		}
		return resultList;
	}

	@Override
	public List<Map<String, String>> selectComboCodeList(Map<String, String> param) {
    	String kindStr = param.get("codeKindList");
    	if(kindStr != null && !"".equals(kindStr)) {
    		String[] codeKindArray = kindStr.split(",");
    		String kindList = "";
    		for(int i=0; i< codeKindArray.length; i++){
    			if(i==0) {
    				kindList += "'"+codeKindArray[i].toString()+"'";
    			} else {
    				kindList += ",'"+codeKindArray[i].toString()+"'";
    			}
    		}
    		param.put("codeKindList", kindList);
    	}

    	List<Map<String, String>> resultList = cm05Mapper.selectComboCodeList(param);
		return resultList;
	}

	@Override
	public List<Map<String, String>> selectPtchildCodeList(Map<String, String> param) {
		return cm05Mapper.selectPtchildCodeList(param);
	}

	@Override
	public Map<String, String> selectCodeInfo(Map<String, String> param) {
		Map<String, String> info = cm05Mapper.selectCodeInfo(param);
		if (info != null && isSpecrtsRequest(param)) {
			filterSpecrtsActiveUsers(Collections.singletonList(info));
		}
		return info;
	}

	private boolean isSpecrtsRequest(Map<String, String> param) {
		if (param == null || "Y".equalsIgnoreCase(param.get("includeInactive"))) {
			return false;
		}
		String codeKind = param.get("codeKind");
		String codeId = param.get("codeId");
		return "SPECRTS".equalsIgnoreCase(codeKind)
				|| (codeId != null && codeId.toUpperCase().startsWith("SPECRTS"));
	}

	/**
	 * 특정권한(CODE_KIND='SPECRTS') 행의 CODE_ETC(콤마 구분 사번)에서
	 * TB_CM06M01.USE_YN = 'Y' 인 활성 사용자만 원래 순서를 유지해 필터링한다.
	 */
	private void filterSpecrtsActiveUsers(List<Map<String, String>> rows) {
		if (rows == null || rows.isEmpty()) {
			return;
		}
		List<Map<String, String>> specRows = new ArrayList<>();
		Set<String> allCandidateIds = new LinkedHashSet<>();

		for (Map<String, String> row : rows) {
			if (row == null) continue;
			String codeKind = row.get("codeKind");
			String codeId = row.get("codeId");
			boolean isSpecrts = "SPECRTS".equalsIgnoreCase(codeKind)
					|| (codeId != null && codeId.toUpperCase().startsWith("SPECRTS") && !"SPECRTS".equalsIgnoreCase(codeId));
			if (!isSpecrts) continue;

			// 코드 자체가 미사용(USE_YN != 'Y')이면 대상자 비움
			String codeUseYn = row.get("useYn");
			if (codeUseYn != null && !"Y".equalsIgnoreCase(codeUseYn.trim())) {
				putCodeEtc(row, "");
				continue;
			}

			String codeEtc = row.get("codeEtc");
			if (codeEtc == null || codeEtc.trim().isEmpty() || "null".equalsIgnoreCase(codeEtc.trim())) {
				continue;
			}
			specRows.add(row);
			for (String raw : codeEtc.split(",")) {
				String uid = raw.trim();
				if (!uid.isEmpty()) {
					allCandidateIds.add(uid);
				}
			}
		}

		if (specRows.isEmpty() || allCandidateIds.isEmpty()) {
			return;
		}

		Map<String, Object> queryParam = new HashMap<>();
		queryParam.put("userIds", new ArrayList<>(allCandidateIds));
		List<String> activeList = cm05Mapper.selectActiveUserIds(queryParam);
		Set<String> activeSet = new HashSet<>();
		if (activeList != null) {
			for (String id : activeList) {
				if (id != null && !id.trim().isEmpty()) {
					activeSet.add(id.trim());
				}
			}
		}

		for (Map<String, String> row : specRows) {
			String codeEtc = row.get("codeEtc");
			List<String> filtered = new ArrayList<>();
			Set<String> seen = new HashSet<>();
			for (String raw : codeEtc.split(",")) {
				String uid = raw.trim();
				if (!uid.isEmpty() && activeSet.contains(uid) && seen.add(uid)) {
					filtered.add(uid);
				}
			}
			putCodeEtc(row, String.join(",", filtered));
		}
	}

	// CamelMap은 put() 시 key를 snake_case 기준으로 변환하므로("codeEtc" -> "codeetc"),
	// CamelMap 인스턴스에는 반드시 "CODE_ETC"로 넣어야 기존 "codeEtc" 키가 덮어씌워진다.
	private void putCodeEtc(Map<String, String> row, String value) {
		if (((Object) row) instanceof CamelMap) {
			row.put("CODE_ETC", value);
		} else {
			row.put("codeEtc", value);
		}
	}

	@Override
	public List<Map<String, String>> selectCodeInfoList(Map<String, String> param) {
		return cm05Mapper.selectCodeInfoList(param);
	}

	@Override
	public int insertCode(Map<String, String> param) throws Exception {
		//프로젝트 코드일경우 자동 채번으로 번호 등록함, 최종 변호는 dzCode에 저장함
		if (("PRJCTCD".equals(param.get("codeKind"))) && ("C".equals(param.get("actionType")))) {
			// 중복프로잭트명이 있는지 체크하여 한건이라도 있으면 오류 발생 시킴
			int dupCount = cm05Mapper.selectPrjectCodeDupCheck(param);
			if (dupCount > 0 ) {
				
			}
			Map<String, String> resultList = cm05Mapper.selectProjectCodeLastNoInfo(param);
			param.put("codeId", "PRJCT" + resultList.get("lastNo").trim());
			param.put("dzCode", resultList.get("lastNo"));
		}
		return cm05Mapper.insertCode(param);
	}

	@Override
	public int deleteCode(Map<String, String> param) {
		return cm05Mapper.deleteCode(param);
	}

	@Override
	public List<Map<String, String>> selectDocTreeList(Map<String, String> param) {
		return cm05Mapper.selectDocTreeList(param);
	}

	@Override
	public List<Map<String, String>> selectDocTreeListAuth(Map<String, String> param) {
		return cm05Mapper.selectDocTreeListAuth(param);
	}

	@Override
	public List<Map<String, String>> selectCheckboxList(Map<String, String> param) {
		return cm05Mapper.selectCheckboxList(param);
	}
	
	@Override
	public List<Map<String, String>> selectMonthCloseChkList(Map<String, String> param) {
		return cm05Mapper.selectMonthCloseChkList(param);
	}

	@Override
	public Map<String, String> selectProjectCodeLastNoInfo(Map<String, String> param) {
		return cm05Mapper.selectProjectCodeLastNoInfo(param);
	}

	@Override
	public int prdtDivInsert(Map<String, String> param) {
		Map<String, String> resultList = cm05Mapper.selectPrdtCodeLastNoInfo(param);
		param.put("codeId", param.get("codeKind") + resultList.get("lastNo").trim());
		param.put("dzCode", resultList.get("lastNo"));
		return cm05Mapper.insertCode(param);
	}

    @Override
	public int selectPrjectCodeDupCheck(Map<String, String> param) {
		return cm05Mapper.selectPrjectCodeDupCheck(param);
	}

	@Override
	public int selectPjtCodeCount(Map<String, String> param) {
		return cm05Mapper.selectPjtCodeCount(param);
	}

	@Override
	public List<Map<String, String>> selectPjtCodeList(Map<String, String> param) {
		return cm05Mapper.selectPjtCodeList(param);
	}

	
}