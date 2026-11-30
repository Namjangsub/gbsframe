package com.dksys.biz.util;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

public class ApprovalLineTypeGuard {
	private static final Logger logger = LoggerFactory.getLogger(ApprovalLineTypeGuard.class);

	private ApprovalLineTypeGuard() {
	}

	public static List<Map<String, String>> moveStagePostToEnd(List<Map<String, String>> approvalList, String label) {
		if (approvalList == null || approvalList.isEmpty()) {
			return approvalList;
		}

		List<Integer> slots = new ArrayList<>();
		List<Map<String, String>> ordered = new ArrayList<>();
		List<Map<String, String>> posts = new ArrayList<>();
		boolean moved = false;

		for (int i = 0; i < approvalList.size(); i++) {
			Map<String, String> item = approvalList.get(i);
			if (isShareLine(item)) {
				continue;
			}
			slots.add(i);
			if (isPost(item)) {
				posts.add(item);
			} else {
				if (!posts.isEmpty()) {
					moved = true;
				}
				ordered.add(item);
			}
		}

		if (!moved) {
			return approvalList;
		}

		ordered.addAll(posts);
		List<Map<String, String>> result = new ArrayList<>(approvalList);
		for (int k = 0; k < slots.size(); k++) {
			result.set(slots.get(k), ordered.get(k));
		}

		logger.warn("결재선 후결 재정렬: label={}, postCount={}", label, posts.size());
		return result;
	}

	public static void convertPostToAppr(List<Map<String, String>> approvalList, String label) {
		if (approvalList == null || approvalList.isEmpty()) {
			return;
		}

		int convertCount = 0;
		for (Map<String, String> item : approvalList) {
			if (!isShareLine(item) && isPost(item)) {
				item.put("lineType", "APPR");
				convertCount++;
			}
		}

		if (convertCount > 0) {
			logger.warn("결재선 후결 변환: label={}, converted_count={}", label, convertCount);
		}
	}

	public static boolean isShareLine(Map<String, String> item) {
		if (item == null) {
			return false;
		}
		String gb = item.get("gb");
		String todoDiv1CodeId = item.get("todoDiv1CodeId");
		String todoDiv2CodeId = item.get("todoDiv2CodeId");

		return "공유".equals(gb)
			|| "TODODIV10".equals(todoDiv1CodeId)
			|| (todoDiv2CodeId != null && todoDiv2CodeId.startsWith("TODODIV1"));
	}

	private static boolean isPost(Map<String, String> item) {
		String t = item.get("lineType");
		return t != null && "POST".equals(t.trim());
	}

	private static final Set<String> EXEC_MID_IDS = new HashSet<>(Arrays.asList("emj8105", "kimjhv"));
	private static final Set<String> EXEC_TOP_IDS = new HashSet<>(Arrays.asList("ceo"));
	private static final Gson SAFE_GSON = new GsonBuilder().disableHtmlEscaping().create();

	/**
	 * QM01/WB24 서버 측 이중 방어 가드:
	 * - 공유 제외 결재행에서 공백/APPR/APPROVAL/결재 유형을 AGREE(합의)로 보정(convertApprToAgree=true)
	 * - 비임원 firstUserId → 일반 결재자 → EMJ8105/kimjhv → ceo → 공유 순으로 정렬하고 결재 순번(sanctnSn/sanCtnSn)을 재부여한다.
	 */
	public static List<Map<String, String>> normalizeTeamManagerApprovalLines(
			List<Map<String, String>> approvalList,
			String firstUserId,
			boolean convertApprToAgree,
			String label) {
		if (approvalList == null || approvalList.isEmpty()) {
			return approvalList;
		}

		String firstKey = firstUserId == null ? "" : firstUserId.trim().toLowerCase(Locale.ROOT);
		List<Map<String, String>> firstItems = new ArrayList<>();
		List<Map<String, String>> normalItems = new ArrayList<>();
		List<Map<String, String>> midExecItems = new ArrayList<>();
		List<Map<String, String>> topExecItems = new ArrayList<>();
		List<Map<String, String>> shareItems = new ArrayList<>();

		int convertedCount = 0;
		for (Map<String, String> item : approvalList) {
			if (item == null) {
				continue;
			}
			if (isShareLine(item)) {
				shareItems.add(item);
				continue;
			}
			if (convertApprToAgree) {
				String rawType = item.get("lineType");
				String trimmedType = rawType == null ? "" : rawType.trim();
				String upperType = trimmedType.toUpperCase(Locale.ROOT);
				if (upperType.isEmpty() || "APPR".equals(upperType) || "APPROVAL".equals(upperType) || "결재".equals(trimmedType)) {
					if (!"AGREE".equals(trimmedType)) {
						convertedCount++;
					}
					item.put("lineType", "AGREE");
					item.put("lineTypeNm", "합의");
				} else if (item.get("lineTypeNm") == null || item.get("lineTypeNm").trim().isEmpty()) {
					if ("AGREE".equals(upperType)) item.put("lineTypeNm", "합의");
					else if ("COOP".equals(upperType)) item.put("lineTypeNm", "협조");
					else if ("POST".equals(upperType)) item.put("lineTypeNm", "후결");
					else if ("REF".equals(upperType) || "REFERENCE".equals(upperType)) item.put("lineTypeNm", "참조");
				}
			}

			String uid = resolveApproverIdKey(item);
			if (EXEC_TOP_IDS.contains(uid)) {
				topExecItems.add(item);
			} else if (EXEC_MID_IDS.contains(uid)) {
				midExecItems.add(item);
			} else if (!firstKey.isEmpty() && firstKey.equals(uid)) {
				firstItems.add(item);
			} else {
				normalItems.add(item);
			}
		}

		List<Map<String, String>> orderedApproval = new ArrayList<>();
		orderedApproval.addAll(firstItems);
		orderedApproval.addAll(normalItems);
		orderedApproval.addAll(midExecItems);
		orderedApproval.addAll(topExecItems);

		boolean reordered = false;
		int origIdx = 0;
		for (Map<String, String> origItem : approvalList) {
			if (origItem == null || isShareLine(origItem)) {
				continue;
			}
			if (origIdx < orderedApproval.size() && orderedApproval.get(origIdx) != origItem) {
				reordered = true;
				break;
			}
			origIdx++;
		}

		int appSeq = 1;
		for (Map<String, String> appItem : orderedApproval) {
			String sn = String.valueOf(appSeq++);
			appItem.put("sanctnSn", sn);
			if (appItem.containsKey("sanCtnSn")) {
				appItem.put("sanCtnSn", sn);
			}
		}

		if (reordered || convertedCount > 0) {
			logger.warn("결재선 임원 후순위/합의 서버 보정: label={}, reordered={}, converted={}", label, reordered, convertedCount);
		}

		List<Map<String, String>> result = new ArrayList<>(orderedApproval.size() + shareItems.size());
		result.addAll(orderedApproval);
		result.addAll(shareItems);
		return result;
	}

	/**
	 * paramMap 내 JSON 결재선 파라미터(key)를 역직렬화하여 정규화/재정렬 후 다시 JSON으로 반영한다.
	 */
	public static void normalizeTeamManagerApprovalJson(
			Map<String, String> paramMap,
			String key,
			String firstUserId,
			boolean convertApprToAgree,
			String label) {
		if (paramMap == null || key == null) {
			return;
		}
		String rawJson = paramMap.get(key);
		if (rawJson == null || rawJson.trim().isEmpty()) {
			return;
		}
		Type listType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();
		List<Map<String, String>> parsed = SAFE_GSON.fromJson(rawJson, listType);
		if (parsed == null || parsed.isEmpty()) {
			return;
		}
		List<Map<String, String>> normalized = normalizeTeamManagerApprovalLines(parsed, firstUserId, convertApprToAgree, label);
		paramMap.put(key, SAFE_GSON.toJson(normalized));
	}

	private static String resolveApproverIdKey(Map<String, String> item) {
		String[] keys = { "todoId", "usrNm", "approverId", "id" };
		for (String k : keys) {
			String v = item.get(k);
			if (v != null && !v.trim().isEmpty()) {
				return v.trim().toLowerCase(Locale.ROOT);
			}
		}
		return "";
	}
}
