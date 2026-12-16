package com.dksys.biz.user.cr.cr06.service.impl;

import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import com.dksys.biz.admin.cm.cm08.service.CM08Svc;
import com.dksys.biz.admin.cm.cm15.service.CM15Svc;
import com.dksys.biz.user.cr.cr06.mapper.CR06Mapper;
import com.dksys.biz.user.cr.cr06.service.CR06Svc;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

@Service
@Transactional(rollbackFor = Exception.class)
public class CR06SvcImpl implements CR06Svc {

	private static final String BATCH_TAG = "CR06";
	private static final String FILE_TRGT_TYP_CR05 = "CR0501P01";
	private static final String PROC_ALL_3 = "ALL_3";
	private static final String PROC_BILL_CLMN = "BILL_CLMN";
	private static final String PROC_CLMN_ONLY = "CLMN_ONLY";

	@Autowired
	CR06Mapper cr06Mapper;

	@Autowired
	CM15Svc cm15Svc;

	@Autowired
	CM08Svc cm08Svc;

	@Override
	public int grid1_selectCount(Map<String, String> paramMap) {
		return cr06Mapper.grid1_selectCount(paramMap);
	}

	@Override
	public List<Map<String, String>> grid1_selectList(Map<String, String> paramMap) {
		return cr06Mapper.grid1_selectList(paramMap);
	}

	@Override
	public List<Map<String, Object>> select_insert_target_modal(Map<String, String> paramMap) {
		return cr06Mapper.select_insert_target_modal(paramMap);
	}

	@Override
	public Map<String, Object> select_cr06_Info(Map<String, String> paramMap) {
		return cr06Mapper.select_cr06_Info(paramMap);
	}

	@Override
	public List<Map<String, Object>> select_cr06_Info_Dtl(Map<String, String> paramMap) {
		return cr06Mapper.select_cr06_Info_Dtl(paramMap);
	}

	@Override
	public List<Map<String, Object>> selectBkacCd(Map<String, String> paramMap) {
		return cr06Mapper.selectBkacCd(paramMap);
	}

	/**
	 * 수금 시점 일괄 등록 (상태별 누락 단계 자동 판별·보완, 단일 트랜잭션)
	 */
	@Override
	public Map<String, Object> insert_cr06(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		Type listMapType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

		// 1. 기본 필수 파라미터 검증
		String coCd = requireText(paramMap.get("coCd"), "회사");
		String ordrsClntCd = requireText(paramMap.get("ordrsClntCd"), "고객사");
		String currCd = requireText(paramMap.get("currCd"), "통화단위");
		String clmnDt = normalizeDate(paramMap.get("clmnDt"), "수금일자");
		String pmntmtdCd = requireText(paramMap.get("pmntmtdCd"), "수금유형");
		String bkacCd = requireText(paramMap.get("bkacCd"), "계좌번호");
		String userId = requireText(paramMap.get("userId"), "사용자ID");
		String pgmId = nvl(paramMap.get("pgmId")).isEmpty() ? "CR0601P01" : nvl(paramMap.get("pgmId"));

		String sellDcsnDt = nvl(paramMap.get("sellDcsnDt")).isEmpty() ? clmnDt : normalizeDate(paramMap.get("sellDcsnDt"), "매출확정일자");
		String sellBillDt = nvl(paramMap.get("sellBillDt")).isEmpty() ? clmnDt : normalizeDate(paramMap.get("sellBillDt"), "계산서발행일자");

		List<Map<String, String>> dtlParam = parseList(gson, paramMap.get("detailArr"), listMapType);
		if (dtlParam.isEmpty()) {
			throw new IllegalArgumentException("일괄 처리할 대상을 1건 이상 선택하세요.");
		}

		// 2. 선택 행 분류 (ALL_3 / BILL_CLMN / CLMN_ONLY)
		List<Map<String, String>> all3List = new ArrayList<>();
		List<Map<String, String>> billClmnList = new ArrayList<>();
		List<Map<String, String>> clmnOnlyList = new ArrayList<>();

		for (Map<String, String> dtl : dtlParam) {
			String procType = nvl(dtl.get("procType"));
			if (PROC_ALL_3.equals(procType)) {
				all3List.add(dtl);
			} else if (PROC_BILL_CLMN.equals(procType)) {
				billClmnList.add(dtl);
			} else if (PROC_CLMN_ONLY.equals(procType)) {
				clmnOnlyList.add(dtl);
			} else {
				throw new IllegalArgumentException("지원하지 않는 처리유형입니다: " + procType);
			}
		}

		boolean needConf = !all3List.isEmpty();
		boolean needBill = !all3List.isEmpty() || !billClmnList.isEmpty();

		// 3. Final Pre-Check #1: 월마감 서버 검증 (실제 실행되는 단계의 일자 전부 검증)
		validateMonthClose(coCd, clmnDt, "수금일자");
		if (needBill) {
			validateMonthClose(coCd, sellBillDt, "계산서발행일자");
		}
		if (needConf) {
			validateMonthClose(coCd, sellDcsnDt, "매출확정일자");
		}

		// 4. Final Pre-Check #2: 실시간 DB 상태/잔액/부가세 혼재 재검증
		Map<String, Map<String, Object>> planCache = new HashMap<>();
		Map<String, BigDecimal> reqAll3ByPlan = new HashMap<>();
		Map<String, BigDecimal> reqClmnOnlyByPlan = new HashMap<>();
		Map<String, BigDecimal> reqTotalClmnAmtByPlan = new HashMap<>();
		Map<String, BigDecimal> reqTotalClmnVatByPlan = new HashMap<>();
		Set<String> seenAll3Plans = new HashSet<>();
		Set<String> seenClmnOnlyPlans = new HashSet<>();
		Set<String> seenBillDcsnKeys = new HashSet<>();

		String commonVatCd = "";
		int scale = "CURR01".equals(currCd) ? 0 : 2;

		BigDecimal totalConfAmt = BigDecimal.ZERO;
		BigDecimal totalBillAmt = BigDecimal.ZERO;
		BigDecimal totalBillVat = BigDecimal.ZERO;
		BigDecimal totalClmnAmt = BigDecimal.ZERO;
		BigDecimal totalClmnVat = BigDecimal.ZERO;

		// 수금 상세 PK((CO_CD, CLMN_NO, ORDRS_NO, CLMN_PLAN_SEQ)) 중복 방지용 합산 버킷
		Map<String, Map<String, Object>> clmnGroupMap = new LinkedHashMap<>();

		for (Map<String, String> dtl : dtlParam) {
			String ordrsNo = requireText(dtl.get("ordrsNo"), "수주번호");
			String clmnPlanSeq = requireText(dtl.get("clmnPlanSeq"), "수금계획순번");
			String procType = nvl(dtl.get("procType"));
			String planKey = ordrsNo + "_" + clmnPlanSeq;

			Map<String, Object> planStatus = planCache.get(planKey);
			if (planStatus == null) {
				Map<String, String> chkParam = new HashMap<>();
				chkParam.put("coCd", coCd);
				chkParam.put("ordrsNo", ordrsNo);
				chkParam.put("clmnPlanSeq", clmnPlanSeq);
				planStatus = cr06Mapper.select_plan_realtime_status(chkParam);
				if (planStatus == null || planStatus.isEmpty()) {
					throw new IllegalStateException("수주(" + ordrsNo + ") 수금계획(" + clmnPlanSeq + ") 정보를 찾을 수 없습니다.");
				}
				if (!ordrsClntCd.equals(nvl(planStatus.get("ordrsClntCd")))) {
					throw new IllegalStateException("수주(" + ordrsNo + ")의 고객사 정보가 일치하지 않습니다.");
				}
				if (!currCd.equals(nvl(planStatus.get("currCd")))) {
					throw new IllegalStateException("수주(" + ordrsNo + ")의 통화단위가 일치하지 않습니다.");
				}
				planCache.put(planKey, planStatus);
			}

			// 부가세 구분 혼재 차단
			String rowVatCd = nvl(planStatus.get("vatCd"));
			if (!rowVatCd.isEmpty()) {
				if (commonVatCd.isEmpty()) {
					commonVatCd = rowVatCd;
				} else if (!commonVatCd.equals(rowVatCd)) {
					throw new IllegalStateException("부가세 구분이 다른 항목(과세/영세·면세)은 함께 일괄 처리할 수 없습니다.");
				}
			}

			BigDecimal vatRate = toBigDecimal(planStatus.get("vatRate"));
			BigDecimal inputAmt = toBigDecimal(dtl.get("inputClmnDtlAmt"));
			BigDecimal inputVat = toBigDecimal(dtl.get("inputClmnDtlVat"));

			if (inputAmt.compareTo(BigDecimal.ZERO) <= 0) {
				throw new IllegalArgumentException("수주(" + ordrsNo + ")의 처리 금액은 0보다 커야 합니다.");
			}
			if (inputVat.compareTo(BigDecimal.ZERO) < 0) {
				throw new IllegalArgumentException("수주(" + ordrsNo + ")의 부가세액은 0 이상이어야 합니다.");
			}

			// 수주의 환율/PJT 정보 보강
			dtl.put("coCd", coCd);
			dtl.put("exrate", nvl(planStatus.get("exrate")).isEmpty() ? "1" : nvl(planStatus.get("exrate")));
			dtl.put("clntPjt", nvl(planStatus.get("clntPjt")));

			if (PROC_ALL_3.equals(procType)) {
				if (!seenAll3Plans.add(planKey)) {
					throw new IllegalArgumentException("동일 수주(" + ordrsNo + ") 수금계획의 미확정 행이 중복 요청되었습니다.");
				}
				BigDecimal billVat = inputAmt.multiply(vatRate).divide(new BigDecimal("100"), scale, RoundingMode.HALF_UP);
				dtl.put("_confAmt", fmtNumber(inputAmt));
				dtl.put("_billAmt", fmtNumber(inputAmt));
				dtl.put("_billVat", fmtNumber(billVat));

				totalConfAmt = totalConfAmt.add(inputAmt);
				totalBillAmt = totalBillAmt.add(inputAmt);
				totalBillVat = totalBillVat.add(billVat);

				reqAll3ByPlan.put(planKey, reqAll3ByPlan.getOrDefault(planKey, BigDecimal.ZERO).add(inputAmt));
			} else if (PROC_BILL_CLMN.equals(procType)) {
				String existSellDcsnNo = requireText(dtl.get("sellDcsnNo"), "매출확정번호");
				String dcsnKey = existSellDcsnNo + "_" + planKey;
				if (!seenBillDcsnKeys.add(dcsnKey)) {
					throw new IllegalArgumentException("동일 매출확정번호(" + existSellDcsnNo + ")가 중복 요청되었습니다.");
				}

				// 기확정 상세 실시간 재조회 (타 사용자 계산서 선발행/삭제 여부 Final Pre-Check)
				Map<String, String> dcsnChkParam = new HashMap<>();
				dcsnChkParam.put("coCd", coCd);
				dcsnChkParam.put("sellDcsnNo", existSellDcsnNo);
				dcsnChkParam.put("ordrsNo", ordrsNo);
				dcsnChkParam.put("clmnPlanSeq", clmnPlanSeq);
				Map<String, Object> dcsnInfo = cr06Mapper.select_unbilled_dcsn_info(dcsnChkParam);
				if (dcsnInfo == null || dcsnInfo.isEmpty()) {
					throw new IllegalStateException("매출확정(" + existSellDcsnNo + ") 내역이 삭제되었거나 존재하지 않습니다.");
				}
				if (!nvl(dcsnInfo.get("sellBillNo")).isEmpty()) {
					throw new IllegalStateException("매출확정(" + existSellDcsnNo + ")은 이미 계산서(" + nvl(dcsnInfo.get("sellBillNo")) + ")가 발행되었습니다. 화면을 새로고침하세요.");
				}

				BigDecimal dbDcsnAmt = toBigDecimal(dcsnInfo.get("sellDcsnDtlAmt"));
				if (dbDcsnAmt.compareTo(BigDecimal.ZERO) <= 0) {
					throw new IllegalStateException("매출확정(" + existSellDcsnNo + ") 금액이 유효하지 않습니다.");
				}
				if (inputAmt.compareTo(dbDcsnAmt) > 0) {
					throw new IllegalArgumentException("매출확정(" + existSellDcsnNo + ")의 수금금액(" + fmtNumber(inputAmt) + ")은 확정금액(" + fmtNumber(dbDcsnAmt) + ")을 초과할 수 없습니다.");
				}

				BigDecimal billVat = dbDcsnAmt.multiply(vatRate).divide(new BigDecimal("100"), scale, RoundingMode.HALF_UP);
				dtl.put("_billAmt", fmtNumber(dbDcsnAmt));
				dtl.put("_billVat", fmtNumber(billVat));

				totalBillAmt = totalBillAmt.add(dbDcsnAmt);
				totalBillVat = totalBillVat.add(billVat);
			} else if (PROC_CLMN_ONLY.equals(procType)) {
				if (!seenClmnOnlyPlans.add(planKey)) {
					throw new IllegalArgumentException("동일 수주(" + ordrsNo + ") 수금계획의 수금전용 행이 중복 요청되었습니다.");
				}
				reqClmnOnlyByPlan.put(planKey, reqClmnOnlyByPlan.getOrDefault(planKey, BigDecimal.ZERO).add(inputAmt));
			}

			reqTotalClmnAmtByPlan.put(planKey, reqTotalClmnAmtByPlan.getOrDefault(planKey, BigDecimal.ZERO).add(inputAmt));
			reqTotalClmnVatByPlan.put(planKey, reqTotalClmnVatByPlan.getOrDefault(planKey, BigDecimal.ZERO).add(inputVat));

			totalClmnAmt = totalClmnAmt.add(inputAmt);
			totalClmnVat = totalClmnVat.add(inputVat);

			// 수금 상세 합산 버킷 누적
			Map<String, Object> bucket = clmnGroupMap.get(planKey);
			if (bucket == null) {
				bucket = new HashMap<>();
				bucket.put("coCd", coCd);
				bucket.put("ordrsNo", ordrsNo);
				bucket.put("clmnPlanSeq", clmnPlanSeq);
				bucket.put("exrate", dtl.get("exrate"));
				bucket.put("clntPjt", dtl.get("clntPjt"));
				bucket.put("amt", BigDecimal.ZERO);
				bucket.put("vat", BigDecimal.ZERO);
				clmnGroupMap.put(planKey, bucket);
			}
			bucket.put("amt", ((BigDecimal) bucket.get("amt")).add(inputAmt));
			bucket.put("vat", ((BigDecimal) bucket.get("vat")).add(inputVat));
		}

		// 4-2. 수금계획별 실시간 잔액 초과 검증
		for (Map.Entry<String, Map<String, Object>> entry : planCache.entrySet()) {
			String planKey = entry.getKey();
			Map<String, Object> status = entry.getValue();
			String ordrsNo = nvl(status.get("ordrsNo"));

			BigDecimal miConfAmt = toBigDecimal(status.get("miConfAmt"));
			BigDecimal befBillAmt = toBigDecimal(status.get("befBillAmt"));
			BigDecimal befClmnAmt = toBigDecimal(status.get("befClmnAmt"));
			BigDecimal miClmnAmt = toBigDecimal(status.get("miClmnAmt"));
			BigDecimal miClmnVat = toBigDecimal(status.get("miClmnVat"));

			BigDecimal reqAll3 = reqAll3ByPlan.getOrDefault(planKey, BigDecimal.ZERO);
			if (reqAll3.compareTo(miConfAmt) > 0) {
				throw new IllegalStateException("수주(" + ordrsNo + ")의 매출확정 요청금액이 미확정 잔액(" + fmtNumber(miConfAmt) + ")을 초과합니다. 최신 상태를 다시 조회하세요.");
			}

			BigDecimal reqClmnOnly = reqClmnOnlyByPlan.getOrDefault(planKey, BigDecimal.ZERO);
			BigDecimal billedUnpaid = befBillAmt.subtract(befClmnAmt);
			if (reqClmnOnly.compareTo(BigDecimal.ZERO) > 0 && reqClmnOnly.compareTo(billedUnpaid) > 0) {
				throw new IllegalStateException("수주(" + ordrsNo + ")의 수금 요청금액이 계산서 발행 미수잔액(" + fmtNumber(billedUnpaid) + ")을 초과합니다. 최신 상태를 다시 조회하세요.");
			}

			BigDecimal reqTotClmn = reqTotalClmnAmtByPlan.getOrDefault(planKey, BigDecimal.ZERO);
			if (reqTotClmn.compareTo(miClmnAmt) > 0) {
				throw new IllegalStateException("수주(" + ordrsNo + ")의 총 수금요청금액이 미수금 잔액(" + fmtNumber(miClmnAmt) + ")을 초과합니다. 최신 상태를 다시 조회하세요.");
			}

			BigDecimal reqTotVat = reqTotalClmnVatByPlan.getOrDefault(planKey, BigDecimal.ZERO);
			if (reqTotVat.compareTo(miClmnVat.add(BigDecimal.ONE)) > 0) {
				throw new IllegalStateException("수주(" + ordrsNo + ")의 수금세액이 미수금 세액(" + fmtNumber(miClmnVat) + ")을 초과합니다.");
			}
		}

		// 5. 첨부파일 업로드 권한 체크
		List<Map<String, String>> uploadFileList = parseList(gson, paramMap.get("uploadFileArr"), listMapType);
		if (!uploadFileList.isEmpty()) {
			Map<String, String> authParam = new HashMap<>();
			authParam.put("jobType", "fileUp");
			authParam.put("coCd", coCd);
			authParam.put("userId", userId);
			authParam.put("comonCd", nvl(paramMap.get("comonCd")));
			cm15Svc.selectFileAuthCheck(authParam);
		}

		// 6. 실행 대상 단계 채번 (상호참조용 번호 선채번)
		int cr05FileTrgtKey = cr06Mapper.select_cr05_seq_next(paramMap);
		Map<String, String> noParam = new HashMap<>();
		noParam.put("coCd", coCd);
		noParam.put("clmnDt", clmnDt);
		String newClmnNo = cr06Mapper.select_cr05_next_no(noParam);

		String newSellBillNo = "";
		int cr04FileTrgtKey = 0;
		if (needBill) {
			cr04FileTrgtKey = cr06Mapper.select_cr04_seq_next(paramMap);
			noParam.put("sellBillDt", sellBillDt);
			newSellBillNo = cr06Mapper.select_cr04_next_no(noParam);
		}

		String newSellDcsnNo = "";
		int cr03FileTrgtKey = 0;
		if (needConf) {
			cr03FileTrgtKey = cr06Mapper.select_cr03_seq_next(paramMap);
			noParam.put("sellDcsnDt", sellDcsnDt);
			newSellDcsnNo = cr06Mapper.select_cr03_next_no(noParam);
		}

		String commonRmk = nvl(paramMap.get("clmnRmk"));
		String sellDcsnRmk = nvl(paramMap.get("sellDcsnRmk")).isEmpty() ? commonRmk : nvl(paramMap.get("sellDcsnRmk"));
		String sellBillRmk = nvl(paramMap.get("sellBillRmk")).isEmpty() ? commonRmk : nvl(paramMap.get("sellBillRmk"));

		// 7. Step 1: 매출확정(TB_CR03M01 / TB_CR03D01) INSERT (ALL_3 행 존재 시)
		if (needConf) {
			Map<String, String> cr03Master = new HashMap<>();
			cr03Master.put("fileTrgtKey", Integer.toString(cr03FileTrgtKey));
			cr03Master.put("coCd", coCd);
			cr03Master.put("sellDcsnNo", newSellDcsnNo);
			cr03Master.put("ordrsClntCd", ordrsClntCd);
			cr03Master.put("sellDcsnDt", sellDcsnDt);
			cr03Master.put("currCd", currCd);
			cr03Master.put("exrate", nvl(paramMap.get("exrate")));
			cr03Master.put("sellDcsnAmt", fmtNumber(totalConfAmt));
			cr03Master.put("sellDcsnRmk", sellDcsnRmk);
			cr03Master.put("etcField1", BATCH_TAG);
			cr03Master.put("etcField2", Integer.toString(cr05FileTrgtKey));
			cr03Master.put("etcField3", newClmnNo);
			cr03Master.put("userId", userId);
			cr03Master.put("pgmId", pgmId);
			cr06Mapper.insert_cr03_master(cr03Master);

			for (Map<String, String> dtl : all3List) {
				Map<String, String> cr03Dtl = new HashMap<>();
				cr03Dtl.put("coCd", coCd);
				cr03Dtl.put("sellDcsnNo", newSellDcsnNo);
				cr03Dtl.put("ordrsNo", dtl.get("ordrsNo"));
				cr03Dtl.put("clmnPlanSeq", dtl.get("clmnPlanSeq"));
				cr03Dtl.put("currCd", currCd);
				cr03Dtl.put("exrate", dtl.get("exrate"));
				cr03Dtl.put("sellDcsnDtlAmt", dtl.get("_confAmt"));
				cr03Dtl.put("sellDcsnDtlRmk", "");
				cr03Dtl.put("userId", userId);
				cr03Dtl.put("pgmId", pgmId);
				cr06Mapper.insert_cr03_dtl(cr03Dtl);

				// 후속 계산서 INSERT에서 사용할 신규 확정번호 세팅
				dtl.put("sellDcsnNo", newSellDcsnNo);
			}
		}

		// 8. Step 2: 매출세금계산서(TB_CR04M01 / TB_CR04D01) INSERT + TB_CR03D01.SELL_BILL_NO 역갱신
		if (needBill) {
			// 화면에서 계산서 세액을 직접 조정해 보낸 경우 우선 반영하되 0 미만 방어
			BigDecimal reqBillVat = paramMap.containsKey("sellBillVat") && !nvl(paramMap.get("sellBillVat")).isEmpty()
					? toBigDecimal(paramMap.get("sellBillVat"))
					: totalBillVat;
			if (reqBillVat.compareTo(BigDecimal.ZERO) < 0) {
				throw new IllegalArgumentException("계산서 세액은 0 이상이어야 합니다.");
			}

			BigDecimal billQty = nvl(paramMap.get("sellBillQty")).isEmpty()
					? BigDecimal.ONE
					: toBigDecimal(paramMap.get("sellBillQty"));
			BigDecimal billPrc = nvl(paramMap.get("sellBillPrc")).isEmpty()
					? totalBillAmt.add(reqBillVat)
					: toBigDecimal(paramMap.get("sellBillPrc"));

			Map<String, String> cr04Master = new HashMap<>();
			cr04Master.put("fileTrgtKey", Integer.toString(cr04FileTrgtKey));
			cr04Master.put("coCd", coCd);
			cr04Master.put("sellBillNo", newSellBillNo);
			cr04Master.put("ordrsClntCd", ordrsClntCd);
			cr04Master.put("sellBillDt", sellBillDt);
			cr04Master.put("currCd", currCd);
			cr04Master.put("exrate", nvl(paramMap.get("exrate")));
			cr04Master.put("sellBillAmt", fmtNumber(totalBillAmt));
			cr04Master.put("sellBillVat", fmtNumber(reqBillVat));
			cr04Master.put("udtResn", nvl(paramMap.get("udtResn")));
			cr04Master.put("sellBillRmk1", nvl(paramMap.get("sellBillRmk1")));
			cr04Master.put("sellBillRmk2", nvl(paramMap.get("sellBillRmk2")));
			cr04Master.put("sellBillRmk3", nvl(paramMap.get("sellBillRmk3")));
			cr04Master.put("sellBillGoods", nvl(paramMap.get("sellBillGoods")));
			cr04Master.put("sellBillSpec", nvl(paramMap.get("sellBillSpec")));
			cr04Master.put("sellBillQty", fmtNumber(billQty));
			cr04Master.put("sellBillPrc", fmtNumber(billPrc));
			cr04Master.put("sellBillRmk", sellBillRmk);
			cr04Master.put("etcField1", BATCH_TAG);
			cr04Master.put("etcField2", Integer.toString(cr05FileTrgtKey));
			cr04Master.put("etcField3", newClmnNo);
			cr04Master.put("userId", userId);
			cr04Master.put("pgmId", pgmId);
			cr06Mapper.insert_cr04_master(cr04Master);

			List<Map<String, String>> billTargets = new ArrayList<>();
			billTargets.addAll(all3List);
			billTargets.addAll(billClmnList);

			for (Map<String, String> dtl : billTargets) {
				Map<String, String> cr04Dtl = new HashMap<>();
				cr04Dtl.put("coCd", coCd);
				cr04Dtl.put("sellBillNo", newSellBillNo);
				cr04Dtl.put("sellDcsnNo", dtl.get("sellDcsnNo"));
				cr04Dtl.put("ordrsNo", dtl.get("ordrsNo"));
				cr04Dtl.put("clmnPlanSeq", dtl.get("clmnPlanSeq"));
				cr04Dtl.put("currCdM", currCd);
				cr04Dtl.put("exrateM", dtl.get("exrate"));
				cr04Dtl.put("sellBillDtlAmt", dtl.get("_billAmt"));
				cr04Dtl.put("sellBillDtlRmk", "");
				cr04Dtl.put("userId", userId);
				cr04Dtl.put("pgmId", pgmId);
				cr06Mapper.insert_cr04_dtl(cr04Dtl);

				// 낙관적 동시성 방어: SELL_BILL_NO IS NULL 조건 포함 UPDATE
				int updated = cr06Mapper.update_cr03_dtl_bill_no(cr04Dtl);
				if (updated == 0) {
					throw new IllegalStateException("매출확정(" + dtl.get("sellDcsnNo") + ")에 다른 계산서가 이미 발행되어 일괄 등록을 취소합니다.");
				}
			}
		}

		// 9. Step 3: 수금(TB_CR05M01 / TB_CR05D01) INSERT
		BigDecimal totalClmnTot = totalClmnAmt.add(totalClmnVat);
		Map<String, String> cr05Master = new HashMap<>();
		cr05Master.put("fileTrgtKey", Integer.toString(cr05FileTrgtKey));
		cr05Master.put("coCd", coCd);
		cr05Master.put("clmnNo", newClmnNo);
		cr05Master.put("ordrsClntCd", ordrsClntCd);
		cr05Master.put("clmnDt", clmnDt);
		cr05Master.put("currCd", currCd);
		cr05Master.put("exrate", nvl(paramMap.get("exrate")));
		cr05Master.put("pmntmtdCd", pmntmtdCd);
		cr05Master.put("bkacCd", bkacCd);
		cr05Master.put("clmnAmt", fmtNumber(totalClmnAmt));
		cr05Master.put("clmnVat", fmtNumber(totalClmnVat));
		cr05Master.put("clmnTot", fmtNumber(totalClmnTot));
		cr05Master.put("clmnRmk", commonRmk);
		cr05Master.put("etcField1", BATCH_TAG);
		cr05Master.put("etcField2", Integer.toString(cr05FileTrgtKey));
		cr05Master.put("etcField3", newSellDcsnNo + "|" + newSellBillNo);
		cr05Master.put("userId", userId);
		cr05Master.put("pgmId", pgmId);
		cr06Mapper.insert_cr05_master(cr05Master);

		String lastPrjctCd = "";
		String lastOrdrsNo = "";
		for (Map<String, Object> bucket : clmnGroupMap.values()) {
			BigDecimal amt = (BigDecimal) bucket.get("amt");
			BigDecimal vat = (BigDecimal) bucket.get("vat");
			BigDecimal tot = amt.add(vat);

			Map<String, String> cr05Dtl = new HashMap<>();
			cr05Dtl.put("coCd", coCd);
			cr05Dtl.put("clmnNo", newClmnNo);
			cr05Dtl.put("ordrsNo", nvl(bucket.get("ordrsNo")));
			cr05Dtl.put("clmnPlanSeq", nvl(bucket.get("clmnPlanSeq")));
			cr05Dtl.put("currCdM", currCd);
			cr05Dtl.put("exrateM", nvl(bucket.get("exrate")));
			cr05Dtl.put("clmnDtlAmt", fmtNumber(amt));
			cr05Dtl.put("clmnDtlVat", fmtNumber(vat));
			cr05Dtl.put("clmnDtlTot", fmtNumber(tot));
			cr05Dtl.put("clmnDtlRmk", "");
			cr05Dtl.put("userId", userId);
			cr05Dtl.put("pgmId", pgmId);
			cr06Mapper.insert_cr05_dtl(cr05Dtl);

			lastPrjctCd = nvl(bucket.get("clntPjt"));
			lastOrdrsNo = nvl(bucket.get("ordrsNo"));
		}

		// 10. Step 4: 첨부파일 저장 (수금 마스터 TB_CR05M01.FILE_TRGT_KEY + CR0501P01 귀속)
		if (!uploadFileList.isEmpty()) {
			Map<String, String> fileParam = new HashMap<>(paramMap);
			fileParam.put("fileTrgtTyp", FILE_TRGT_TYP_CR05);
			fileParam.put("fileTrgtKey", Integer.toString(cr05FileTrgtKey));
			fileParam.put("clntCd", ordrsClntCd);
			fileParam.put("prjctCd", lastPrjctCd);
			fileParam.put("ordrsNo", lastOrdrsNo);
			cm08Svc.uploadFile(fileParam, mRequest);
		}

		// 결과 요약 반환
		List<String> createdSteps = new ArrayList<>();
		if (!newSellDcsnNo.isEmpty()) {
			createdSteps.add("매출확정(" + newSellDcsnNo + ")");
		}
		if (!newSellBillNo.isEmpty()) {
			createdSteps.add("계산서(" + newSellBillNo + ")");
		}
		createdSteps.add("수금(" + newClmnNo + ")");

		Map<String, Object> resultMap = new HashMap<>();
		resultMap.put("fileTrgtKey", cr05FileTrgtKey);
		resultMap.put("sellDcsnNo", newSellDcsnNo);
		resultMap.put("sellBillNo", newSellBillNo);
		resultMap.put("clmnNo", newClmnNo);
		resultMap.put("resultMessage", "일괄 등록이 완료되었습니다.\n- 처리내역: " + String.join(", ", createdSteps));
		return resultMap;
	}

	/**
	 * 일괄 수정 (마스터 일자/결제정보/계산서 출력정보/비고/첨부파일, 단일 트랜잭션)
	 */
	@Override
	public int update_cr06(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception {
		Gson gson = new GsonBuilder().disableHtmlEscaping().create();
		Type listMapType = new TypeToken<ArrayList<Map<String, String>>>() {}.getType();

		String fileTrgtKey = requireText(paramMap.get("fileTrgtKey"), "파일대상KEY");
		String userId = requireText(paramMap.get("userId"), "사용자ID");
		String pgmId = nvl(paramMap.get("pgmId")).isEmpty() ? "CR0601P01" : nvl(paramMap.get("pgmId"));
		String newClmnDt = normalizeDate(paramMap.get("clmnDt"), "수금일자");
		String pmntmtdCd = requireText(paramMap.get("pmntmtdCd"), "수금유형");
		String bkacCd = requireText(paramMap.get("bkacCd"), "계좌번호");

		// 1. Final Pre-Check: 실시간 DB 최신 상태 재조회
		Map<String, String> keyParam = new HashMap<>();
		keyParam.put("fileTrgtKey", fileTrgtKey);
		Map<String, Object> batchInfo = cr06Mapper.select_cr06_batch_info(keyParam);
		if (batchInfo == null || batchInfo.isEmpty()) {
			throw new IllegalStateException("수정할 수금 자료가 존재하지 않거나 이미 삭제되었습니다.");
		}

		String coCd = nvl(batchInfo.get("coCd"));
		String clmnNo = nvl(batchInfo.get("clmnNo"));
		String oldClmnDt = nvl(batchInfo.get("clmnDtYmd"));
		boolean isBatch = BATCH_TAG.equals(nvl(batchInfo.get("batchTag")));
		String linkedSellDcsnNo = isBatch ? nvl(batchInfo.get("batchSellDcsnNo")) : "";
		String linkedSellBillNo = isBatch ? nvl(batchInfo.get("batchSellBillNo")) : "";
		String oldSellDcsnDt = nvl(batchInfo.get("sellDcsnDtYmd"));
		String oldSellBillDt = nvl(batchInfo.get("sellBillDtYmd"));

		// 2. Final Pre-Check: 변경 전/후 모든 해당 일자 월마감 검증
		if (!oldClmnDt.isEmpty()) {
			validateMonthClose(coCd, oldClmnDt, "기존 수금일자");
		}
		validateMonthClose(coCd, newClmnDt, "수금일자");

		String newSellBillDt = "";
		if (!linkedSellBillNo.isEmpty()) {
			newSellBillDt = nvl(paramMap.get("sellBillDt")).isEmpty() ? oldSellBillDt : normalizeDate(paramMap.get("sellBillDt"), "계산서발행일자");
			if (!oldSellBillDt.isEmpty()) {
				validateMonthClose(coCd, oldSellBillDt, "기존 계산서발행일자");
			}
			validateMonthClose(coCd, newSellBillDt, "계산서발행일자");
		}

		String newSellDcsnDt = "";
		if (!linkedSellDcsnNo.isEmpty()) {
			newSellDcsnDt = nvl(paramMap.get("sellDcsnDt")).isEmpty() ? oldSellDcsnDt : normalizeDate(paramMap.get("sellDcsnDt"), "매출확정일자");
			if (!oldSellDcsnDt.isEmpty()) {
				validateMonthClose(coCd, oldSellDcsnDt, "기존 매출확정일자");
			}
			validateMonthClose(coCd, newSellDcsnDt, "매출확정일자");
		}

		// 3. 첨부파일 업로드/삭제 권한 체크
		List<Map<String, String>> uploadFileList = parseList(gson, paramMap.get("uploadFileArr"), listMapType);
		Map<String, String> authParam = new HashMap<>();
		authParam.put("userId", userId);
		authParam.put("coCd", coCd);
		authParam.put("comonCd", nvl(paramMap.get("comonCd")));

		if (!uploadFileList.isEmpty()) {
			authParam.put("jobType", "fileUp");
			cm15Svc.selectFileAuthCheck(authParam);
		}

		String[] deleteFileArr = gson.fromJson(nvl(paramMap.get("deleteFileArr")).isEmpty() ? "[]" : paramMap.get("deleteFileArr"), String[].class);
		List<String> deleteFileList = deleteFileArr != null ? Arrays.asList(deleteFileArr) : new ArrayList<>();
		for (String fileKey : deleteFileList) {
			Map<String, String> fileInfo = cm08Svc.selectFileInfo(fileKey);
			if (fileInfo != null) {
				authParam.put("comonCd", fileInfo.get("comonCd"));
				authParam.put("jobType", "fileDelete");
				cm15Svc.selectFileAuthCheck(authParam);
			}
		}

		// 4. 수금 마스터(TB_CR05M01) 수정
		String commonRmk = nvl(paramMap.get("clmnRmk"));
		Map<String, String> updCr05 = new HashMap<>();
		updCr05.put("fileTrgtKey", fileTrgtKey);
		updCr05.put("coCd", coCd);
		updCr05.put("clmnNo", clmnNo);
		updCr05.put("clmnDt", newClmnDt);
		updCr05.put("pmntmtdCd", pmntmtdCd);
		updCr05.put("bkacCd", bkacCd);
		updCr05.put("clmnRmk", commonRmk);
		updCr05.put("userId", userId);
		updCr05.put("pgmId", pgmId);
		int result = cr06Mapper.update_cr05_master(updCr05);

		// 5. 일괄 연결 계산서 마스터(TB_CR04M01) 수정
		if (!linkedSellBillNo.isEmpty()) {
			Map<String, String> updCr04 = new HashMap<>();
			updCr04.put("coCd", coCd);
			updCr04.put("sellBillNo", linkedSellBillNo);
			updCr04.put("sellBillDt", newSellBillDt);
			updCr04.put("udtResn", nvl(paramMap.get("udtResn")));
			updCr04.put("sellBillRmk1", nvl(paramMap.get("sellBillRmk1")));
			updCr04.put("sellBillRmk2", nvl(paramMap.get("sellBillRmk2")));
			updCr04.put("sellBillRmk3", nvl(paramMap.get("sellBillRmk3")));
			updCr04.put("sellBillGoods", nvl(paramMap.get("sellBillGoods")));
			updCr04.put("sellBillSpec", nvl(paramMap.get("sellBillSpec")));
			updCr04.put("sellBillQty", nvl(paramMap.get("sellBillQty")).isEmpty() ? "1" : fmtNumber(toBigDecimal(paramMap.get("sellBillQty"))));
			updCr04.put("sellBillPrc", nvl(paramMap.get("sellBillPrc")).isEmpty() ? "0" : fmtNumber(toBigDecimal(paramMap.get("sellBillPrc"))));
			updCr04.put("sellBillRmk", nvl(paramMap.get("sellBillRmk")).isEmpty() ? commonRmk : nvl(paramMap.get("sellBillRmk")));
			updCr04.put("userId", userId);
			updCr04.put("pgmId", pgmId);
			cr06Mapper.update_cr04_master(updCr04);
		}

		// 6. 일괄 연결 매출확정 마스터(TB_CR03M01) 수정
		if (!linkedSellDcsnNo.isEmpty()) {
			Map<String, String> updCr03 = new HashMap<>();
			updCr03.put("coCd", coCd);
			updCr03.put("sellDcsnNo", linkedSellDcsnNo);
			updCr03.put("sellDcsnDt", newSellDcsnDt);
			updCr03.put("sellDcsnRmk", nvl(paramMap.get("sellDcsnRmk")).isEmpty() ? commonRmk : nvl(paramMap.get("sellDcsnRmk")));
			updCr03.put("userId", userId);
			updCr03.put("pgmId", pgmId);
			cr06Mapper.update_cr03_master(updCr03);
		}

		// 7. 첨부파일 업로드/삭제 (CR0501P01 귀속 유지)
		if (!uploadFileList.isEmpty()) {
			Map<String, String> fileParam = new HashMap<>(paramMap);
			fileParam.put("fileTrgtTyp", FILE_TRGT_TYP_CR05);
			fileParam.put("fileTrgtKey", fileTrgtKey);
			fileParam.put("coCd", coCd);
			fileParam.put("clntCd", nvl(batchInfo.get("ordrsClntCd")));
			cm08Svc.uploadFile(fileParam, mRequest);
		}
		for (String fileKey : deleteFileList) {
			cm08Svc.deleteFile(fileKey);
		}

		return result;
	}

	/**
	 * 일괄 삭제 (CR06_BATCH 세트 역순 원자 삭제, 단일 트랜잭션)
	 */
	@Override
	public int delete_cr06(Map<String, String> paramMap) throws Exception {
		String fileTrgtKey = requireText(paramMap.get("fileTrgtKey"), "파일대상KEY");
		String userId = requireText(paramMap.get("userId"), "사용자ID");

		// 1. Final Pre-Check: 실시간 DB 재조회
		Map<String, String> keyParam = new HashMap<>();
		keyParam.put("fileTrgtKey", fileTrgtKey);
		Map<String, Object> batchInfo = cr06Mapper.select_cr06_batch_info(keyParam);
		if (batchInfo == null || batchInfo.isEmpty()) {
			throw new IllegalStateException("삭제할 수금 자료가 존재하지 않거나 이미 삭제되었습니다.");
		}

		String coCd = nvl(batchInfo.get("coCd"));
		String clmnNo = nvl(batchInfo.get("clmnNo"));
		String batchTag = nvl(batchInfo.get("batchTag"));
		if (!BATCH_TAG.equals(batchTag)) {
			throw new IllegalStateException("일괄처리(CR06)로 등록된 건만 일괄 삭제할 수 있습니다. 개별 등록 건은 기존 수금관리(CR05) 화면에서 삭제하세요.");
		}

		String sellDcsnNo = nvl(batchInfo.get("batchSellDcsnNo"));
		String sellBillNo = nvl(batchInfo.get("batchSellBillNo"));
		String clmnDtYmd = nvl(batchInfo.get("clmnDtYmd"));
		String sellBillDtYmd = nvl(batchInfo.get("sellBillDtYmd"));
		String sellDcsnDtYmd = nvl(batchInfo.get("sellDcsnDtYmd"));

		// 2. Final Pre-Check: 3개 일자 월마감 검증
		if (!clmnDtYmd.isEmpty()) {
			validateMonthClose(coCd, clmnDtYmd, "수금일자");
		}
		if (!sellBillNo.isEmpty() && !sellBillDtYmd.isEmpty()) {
			validateMonthClose(coCd, sellBillDtYmd, "계산서발행일자");
		}
		if (!sellDcsnNo.isEmpty() && !sellDcsnDtYmd.isEmpty()) {
			validateMonthClose(coCd, sellDcsnDtYmd, "매출확정일자");
		}

		// 3. Final Pre-Check: 연결 세트 무결성 검증
		if (!sellBillNo.isEmpty()) {
			String billTag = nvl(batchInfo.get("billBatchTag"));
			String billClmnNo = nvl(batchInfo.get("billBatchClmnNo"));
			if (!billTag.isEmpty() && (!BATCH_TAG.equals(billTag) || !clmnNo.equals(billClmnNo))) {
				throw new IllegalStateException("연결된 계산서(" + sellBillNo + ")의 일괄 연계 정보가 일치하지 않아 삭제할 수 없습니다.");
			}
		}
		if (!sellDcsnNo.isEmpty()) {
			String confTag = nvl(batchInfo.get("confBatchTag"));
			String confClmnNo = nvl(batchInfo.get("confBatchClmnNo"));
			if (!confTag.isEmpty() && (!BATCH_TAG.equals(confTag) || !clmnNo.equals(confClmnNo))) {
				throw new IllegalStateException("연결된 매출확정(" + sellDcsnNo + ")의 일괄 연계 정보가 일치하지 않아 삭제할 수 없습니다.");
			}
			Map<String, String> integrityParam = new HashMap<>();
			integrityParam.put("coCd", coCd);
			integrityParam.put("sellDcsnNo", sellDcsnNo);
			integrityParam.put("sellBillNo", sellBillNo);
			int otherBillCnt = cr06Mapper.select_cr06_other_bill_cnt(integrityParam);
			if (otherBillCnt > 0) {
				throw new IllegalStateException("매출확정(" + sellDcsnNo + ")에 다른 세금계산서가 연결되어 있어 일괄 삭제할 수 없습니다.");
			}
		}

		// 4. 첨부파일 삭제 권한 체크 (CR0501P01 귀속 기준)
		Map<String, String> fileListParam = new HashMap<>();
		fileListParam.put("fileTrgtTyp", FILE_TRGT_TYP_CR05);
		fileListParam.put("fileTrgtKey", fileTrgtKey);
		List<Map<String, String>> deleteFileList = cm08Svc.selectFileListAll(fileListParam);
		if (deleteFileList != null && !deleteFileList.isEmpty()) {
			Map<String, String> authParam = new HashMap<>();
			authParam.put("jobType", "fileDelete");
			authParam.put("coCd", coCd);
			authParam.put("userId", userId);
			for (Map<String, String> fileDtl : deleteFileList) {
				authParam.put("comonCd", fileDtl.get("comonCd"));
				cm15Svc.selectFileAuthCheck(authParam);
			}
		}

		// 5. 역순 원자 삭제: 수금(CR05) -> 계산서(CR04) & CR03.SELL_BILL_NO 해제 -> 매출확정(CR03)
		Map<String, String> delParam = new HashMap<>();
		delParam.put("coCd", coCd);
		delParam.put("clmnNo", clmnNo);
		delParam.put("sellBillNo", sellBillNo);
		delParam.put("sellDcsnNo", sellDcsnNo);

		cr06Mapper.delete_cr05_dtl_all(delParam);
		int result = cr06Mapper.delete_cr05_master(delParam);

		if (!sellBillNo.isEmpty()) {
			// 기존 개별 확정건(BILL_CLMN 보완 건)의 경우에도 SELL_BILL_NO를 NULL로 안전 원복
			cr06Mapper.clear_cr03_dtl_bill_no(delParam);
			cr06Mapper.delete_cr04_dtl_all(delParam);
			cr06Mapper.delete_cr04_master(delParam);
		}

		if (!sellDcsnNo.isEmpty()) {
			cr06Mapper.delete_cr03_dtl_all(delParam);
			cr06Mapper.delete_cr03_master(delParam);
		}

		// 6. 첨부파일 삭제
		if (deleteFileList != null && !deleteFileList.isEmpty()) {
			for (Map<String, String> fileDtl : deleteFileList) {
				String fileKey = nvl(fileDtl.get("fileKey"));
				if (!fileKey.isEmpty()) {
					cm08Svc.deleteFile(fileKey);
				}
			}
		}

		return result;
	}

	private void validateMonthClose(String coCd, String yyyymmdd, String label) {
		Map<String, String> chkParam = new HashMap<>();
		chkParam.put("coCd", coCd);
		chkParam.put("chkValue", yyyymmdd);
		Map<String, Object> closeInfo = cr06Mapper.select_month_close_chk(chkParam);
		if (closeInfo != null && "Y".equals(nvl(closeInfo.get("sellCloseYn")))) {
			String closeDt = nvl(closeInfo.get("sellCloseDt"));
			throw new IllegalStateException(label + "(" + formatYmd(yyyymmdd) + ")은 마감된 일자입니다. 매출마감일(" + closeDt + ") 이전 데이터는 처리할 수 없습니다.");
		}
	}

	private List<Map<String, String>> parseList(Gson gson, String json, Type type) {
		if (json == null || json.trim().isEmpty()) {
			return new ArrayList<>();
		}
		List<Map<String, String>> parsed = gson.fromJson(json, type);
		return parsed != null ? parsed : new ArrayList<>();
	}

	private String requireText(String val, String label) {
		String trimmed = nvl(val);
		if (trimmed.isEmpty()) {
			throw new IllegalArgumentException(label + " 값이 누락되었습니다.");
		}
		return trimmed;
	}

	private String normalizeDate(String dt, String label) {
		String cleaned = nvl(dt).replaceAll("[^0-9]", "");
		if (cleaned.length() != 8) {
			throw new IllegalArgumentException(label + " 형식이 올바르지 않습니다. (YYYY-MM-DD)");
		}
		return cleaned;
	}

	private String formatYmd(String yyyymmdd) {
		if (yyyymmdd != null && yyyymmdd.length() == 8) {
			return yyyymmdd.substring(0, 4) + "-" + yyyymmdd.substring(4, 6) + "-" + yyyymmdd.substring(6, 8);
		}
		return nvl(yyyymmdd);
	}

	private BigDecimal toBigDecimal(Object val) {
		String str = nvl(val).replace(",", "");
		if (str.isEmpty()) {
			return BigDecimal.ZERO;
		}
		try {
			return new BigDecimal(str);
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("숫자 형식이 올바르지 않습니다: " + str);
		}
	}

	private String fmtNumber(BigDecimal val) {
		if (val == null || val.compareTo(BigDecimal.ZERO) == 0) {
			return "0";
		}
		return val.stripTrailingZeros().toPlainString();
	}

	private String nvl(Object val) {
		return val == null ? "" : String.valueOf(val).trim();
	}
}
