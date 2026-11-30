package com.dksys.biz.admin.cm.cm10.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dksys.biz.admin.cm.cm10.mapper.CM10Mapper;
import com.dksys.biz.admin.cm.cm10.service.CM10Svc;
import com.dksys.biz.user.am.am11.mapper.AM11Mapper;

@Service
@Transactional(rollbackFor = Exception.class)
public class CM10SvcImpl implements CM10Svc {

    private static final Map<String, String> TODO_DIV2_PAIR_MAP;
    static {
        Map<String, String> map = new HashMap<>();
        map.put("TODODIV2020", "TODODIV1040");
        map.put("TODODIV1040", "TODODIV2020");
        map.put("TODODIV2030", "TODODIV1050");
        map.put("TODODIV1050", "TODODIV2030");
        map.put("TODODIV2060", "TODODIV1030");
        map.put("TODODIV1030", "TODODIV2060");
        map.put("TODODIV2090", "TODODIV1090");
        map.put("TODODIV1090", "TODODIV2090");
        map.put("TODODIV2100", "TODODIV1100");
        map.put("TODODIV1100", "TODODIV2100");
        map.put("TODODIV2120", "TODODIV1120");
        map.put("TODODIV1120", "TODODIV2120");
        map.put("TODODIV2300", "TODODIV1300");
        map.put("TODODIV1300", "TODODIV2300");
        map.put("TODODIV2040", "TODODIV1080");
        map.put("TODODIV1080", "TODODIV2040");
        TODO_DIV2_PAIR_MAP = Collections.unmodifiableMap(map);
    }
	
    @Autowired
    CM10Mapper cm10Mapper;

    @Autowired(required = false)
    AM11Mapper am11Mapper;
    
	@Override
	public int selectShipNCount(Map<String, String> paramMap) {
		return cm10Mapper.selectShipNCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectShipNList(Map<String, String> paramMap) {
		return cm10Mapper.selectShipNList(paramMap);
	}
    
	@Override
	public int selectOrdrgNCount(Map<String, String> paramMap) {
		return cm10Mapper.selectOrdrgNCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectOrdrgNList(Map<String, String> paramMap) {
		return cm10Mapper.selectOrdrgNList(paramMap);
	}

	@Override
	public int selectReqNCount(Map<String, String> paramMap) {
		// TODO Auto-generated method stub
		return cm10Mapper.selectReqNCount(paramMap);
	}

	@Override
	public List<Map<String, String>> selectReqNList(Map<String, String> paramMap) {
		return cm10Mapper.selectReqNList(paramMap);
	}
	
	@Override
	public int selectTaxNCount(Map<String, String> paramMap) {
		return cm10Mapper.selectTaxNCount(paramMap);
	}
	
	@Override
	public List<Map<String, String>> selectTaxNList(Map<String, String> paramMap) {
		return cm10Mapper.selectTaxNList(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowProjectList(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowProjectList(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowProjectSummaryList(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowProjectSummaryList(paramMap);
	}

	@Override
	public Map<String, Object> selectTaskFlowStepStatus(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowStepStatus(paramMap);
	}

	@Override
	public Map<String, Object> selectTaskFlowStepStatusCm1002(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowStepStatusCm1002(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowWbsSchedule(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowWbsSchedule(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowWbsIssueList(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowWbsIssueList(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowCustomerSummaryList(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowCustomerSummaryList(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowCustomerBaseList(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowCustomerBaseList(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowCustomerSummaryBatch(Map<String, Object> paramMap) {
		if (paramMap == null) {
			return java.util.Collections.emptyList();
		}
		Object rawList = paramMap.get("clntCdList");
		if (!(rawList instanceof List) || ((List<?>) rawList).isEmpty()) {
			return java.util.Collections.emptyList();
		}
		return cm10Mapper.selectTaskFlowCustomerSummaryBatch(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowCustomerOrderList(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowCustomerOrderList(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowCustomerWbsSchedule(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowCustomerWbsSchedule(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectTaskFlowCustomerWbsIssueList(Map<String, String> paramMap) {
		return cm10Mapper.selectTaskFlowCustomerWbsIssueList(paramMap);
	}

	@Override
	public Map<String, Object> selectOrdrgIssueProgressDetail(Map<String, String> paramMap) {
		return cm10Mapper.selectOrdrgIssueProgressDetail(paramMap);
	}

	private String trimToEmpty(Object value) {
		return value == null ? "" : String.valueOf(value).trim();
	}

	@Override
	@Transactional(readOnly = true)
	public Map<String, Object> selectTodoApprovalProgress(Map<String, String> paramMap) {
		Map<String, Object> result = new HashMap<>();
		result.put("amAppliedYn", "N");
		result.put("lineList", Collections.emptyList());
		if (paramMap == null) {
			return result;
		}

		String coCd = trimToEmpty(paramMap.get("coCd"));
		String todoKey = trimToEmpty(paramMap.get("todoKey"));
		String todoNo = trimToEmpty(paramMap.get("todoNo"));
		String todoDiv2CodeId = trimToEmpty(paramMap.get("todoDiv2CodeId"));
		String histNo = trimToEmpty(paramMap.get("histNo"));
		if (todoNo.isEmpty() || todoDiv2CodeId.isEmpty() || "TODODIV9999".equals(todoDiv2CodeId)) {
			return result;
		}

		boolean isCr02Doc = "TODODIV2100".equals(todoDiv2CodeId) || "TODODIV1100".equals(todoDiv2CodeId);
		String pairedDiv2 = TODO_DIV2_PAIR_MAP.get(todoDiv2CodeId);

		// 1. AM 전자결재 문서 존재 여부 확인 (읽기 전용 조회 - 열람 이력/감사 로그 부작용 배제)
		if (am11Mapper != null) {
			Map<String, Object> amLookup = new HashMap<>();
			amLookup.put("erpBizKey", todoNo);
			if (!todoKey.isEmpty()) {
				amLookup.put("todoKey", todoKey);
			}
			amLookup.put("todoDiv2CodeId", todoDiv2CodeId);
			if (!coCd.isEmpty()) {
				amLookup.put("coCd", coCd);
			}
			if (isCr02Doc && !histNo.isEmpty()) {
				amLookup.put("histNo", histNo);
			}

			String docId = trimToEmpty(am11Mapper.selectDocIdByBizKey(amLookup));
			if (docId.isEmpty() && pairedDiv2 != null) {
				amLookup.put("todoDiv2CodeId", pairedDiv2);
				docId = trimToEmpty(am11Mapper.selectDocIdByBizKey(amLookup));
			}

			if (!docId.isEmpty()) {
				Map<String, Object> docParam = new HashMap<>();
				docParam.put("docId", docId);
				Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(docParam);
				String docStatus = docInfo != null ? trimToEmpty(docInfo.get("docStatus")) : "";
				boolean isCanceledDoc = "CANCEL".equalsIgnoreCase(docStatus)
						|| "CANCELLED".equalsIgnoreCase(docStatus)
						|| "CANCELED".equalsIgnoreCase(docStatus);
				if (docInfo != null && !isCanceledDoc) {
					List<Map<String, Object>> amLines = am11Mapper.selectApprovalLineList(docParam);
					if (amLines != null && !amLines.isEmpty()) {
						result.put("amAppliedYn", "Y");
						result.put("docId", docId);
						result.put("docNo", trimToEmpty(docInfo.get("docNo")));
						result.put("docStatus", docStatus);
						result.put("docStatusNm", trimToEmpty(docInfo.get("docStatusNm")));
						result.put("lineList", amLines);
						return result;
					}
				}
			}
		}

		// 2. AM 미적용(기존 WB20) 건: 동일 문서의 결재/공유 전체 라인 조회
		List<String> div2List = new ArrayList<>();
		div2List.add(todoDiv2CodeId);
		if (pairedDiv2 != null && !div2List.contains(pairedDiv2)) {
			div2List.add(pairedDiv2);
		}
		Map<String, Object> legacyParam = new HashMap<>();
		legacyParam.put("todoNo", todoNo);
		legacyParam.put("div2List", div2List);
		if (!coCd.isEmpty()) {
			legacyParam.put("coCd", coCd);
		}
		if (isCr02Doc && !histNo.isEmpty()) {
			legacyParam.put("histNo", histNo);
		}
		List<Map<String, Object>> wbLines = cm10Mapper.selectLegacyTodoApprovalLines(legacyParam);
		result.put("amAppliedYn", "N");
		result.put("lineList", wbLines != null ? wbLines : Collections.emptyList());
		return result;
	}
}