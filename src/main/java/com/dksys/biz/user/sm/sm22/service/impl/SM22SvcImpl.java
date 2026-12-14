package com.dksys.biz.user.sm.sm22.service.impl;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dksys.biz.user.sm.sm22.mapper.SM22Mapper;
import com.dksys.biz.user.sm.sm22.service.SM22Svc;

@Service
@Transactional(rollbackFor = Exception.class)
public class SM22SvcImpl implements SM22Svc {

    private static final Pattern DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    @Autowired
    private SM22Mapper sm22Mapper;

    @Override
    public List<Map<String, Object>> selectAsSpareChecklist(Map<String, Object> paramMap) {
        Map<String, Object> queryParam = new HashMap<String, Object>();
        if (paramMap != null) {
            queryParam.putAll(paramMap);
        }

        List<String> partCdList = toStringList(queryParam.get("partCdList"), queryParam.get("partCd"));
        List<String> ordrgStsList = toStringList(queryParam.get("ordrgStsList"), queryParam.get("ordrgSts"));
        List<String> inStsList = toStringList(queryParam.get("inStsList"), queryParam.get("inSts"));
        List<String> rawLgistStsList = toStringList(queryParam.get("lgistStsCdList"), queryParam.get("lgistStsCd"));

        if (!partCdList.isEmpty()) {
            queryParam.put("partCdList", partCdList);
        } else {
            queryParam.remove("partCdList");
        }
        if (!ordrgStsList.isEmpty()) {
            queryParam.put("ordrgStsList", ordrgStsList);
        } else {
            queryParam.remove("ordrgStsList");
        }
        if (!inStsList.isEmpty()) {
            queryParam.put("inStsList", inStsList);
        } else {
            queryParam.remove("inStsList");
        }

        List<String> lgistStsCodes = new ArrayList<String>();
        boolean includeUnset = false;
        for (String code : rawLgistStsList) {
            if ("UNSET".equalsIgnoreCase(code)) {
                includeUnset = true;
            } else {
                lgistStsCodes.add(code);
            }
        }
        queryParam.put("lgistStsIncludeUnset", includeUnset ? "Y" : "N");
        if (!lgistStsCodes.isEmpty()) {
            queryParam.put("lgistStsCodes", lgistStsCodes);
        } else {
            queryParam.remove("lgistStsCodes");
        }

        return sm22Mapper.selectAsSpareChecklist(queryParam);
    }

    @Override
    public List<Map<String, Object>> selectOrderListByReqNo(Map<String, Object> paramMap) {
        return sm22Mapper.selectOrderListByReqNo(paramMap);
    }

    @Override
    public List<Map<String, Object>> selectInListByReqNo(Map<String, Object> paramMap) {
        return sm22Mapper.selectInListByReqNo(paramMap);
    }

    @Override
    public List<Map<String, Object>> selectLgistListByReqNo(Map<String, Object> paramMap) {
        return sm22Mapper.selectLgistListByReqNo(paramMap);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int saveChecklist(Map<String, Object> paramMap) throws Exception {
        Object itemsObj = paramMap.get("items");
        if (!(itemsObj instanceof List)) {
            throw new IllegalArgumentException("저장할 체크리스트 항목이 없습니다.");
        }

        List<Map<String, Object>> items = (List<Map<String, Object>>) itemsObj;
        if (items.isEmpty()) {
            throw new IllegalArgumentException("저장할 체크리스트 항목이 없습니다.");
        }

        String defaultUserId = trimToEmpty(paramMap.get("userId"));
        String defaultPgmId = trimToEmpty(paramMap.get("pgmId"));
        if (defaultPgmId.isEmpty()) {
            defaultPgmId = "SM2201M01";
        }

        int savedCount = 0;
        Set<String> seenKeys = new HashSet<String>();

        for (Map<String, Object> rawItem : items) {
            String coCd = trimToEmpty(rawItem.get("coCd"));
            String reqNo = trimToEmpty(rawItem.get("reqNo"));
            if (coCd.isEmpty() || reqNo.isEmpty()) {
                throw new IllegalArgumentException("회사코드(coCd) 또는 발주요청번호(reqNo)가 누락되었습니다.");
            }
            String dedupKey = coCd + "|" + reqNo;
            if (!seenKeys.add(dedupKey)) {
                throw new IllegalArgumentException("동일한 발주요청번호가 중복 전송되었습니다. (요청번호: " + reqNo + ")");
            }

            String lgistStsCd = trimToEmpty(rawItem.get("lgistStsCd"));
            String packDt = normalizeDate(rawItem.get("packDt"), "포장일자", reqNo);
            String sendDt = normalizeDate(rawItem.get("sendDt"), "발송일자", reqNo);
            String dlvryDt = normalizeDate(rawItem.get("dlvryDt"), "배송완료일자", reqNo);
            String invoiceNo = trimToEmpty(rawItem.get("invoiceNo"));
            String mngId = trimToEmpty(rawItem.get("mngId"));
            String chkRmk = trimToEmpty(rawItem.get("chkRmk"));
            if (invoiceNo.getBytes(StandardCharsets.UTF_8).length > 100) {
                throw new IllegalArgumentException("송장/운송번호는 100바이트를 초과할 수 없습니다. (요청번호: " + reqNo + ")");
            }
            if (chkRmk.getBytes(StandardCharsets.UTF_8).length > 1000) {
                throw new IllegalArgumentException("체크리스트 비고는 1000바이트를 초과할 수 없습니다. (요청번호: " + reqNo + ")");
            }
            String userId = trimToEmpty(rawItem.get("userId"));
            if (userId.isEmpty()) {
                userId = defaultUserId;
            }
            if (userId.isEmpty()) {
                throw new IllegalArgumentException("로그인 사용자 정보가 누락되었습니다.");
            }

            long clientVerNo = parseLongSafe(rawItem.get("verNo"), 0L);

            // Final Pre-Check 1: 원천 발주요청서(TB_QM01M01) 실시간 존재 확인
            Map<String, Object> keyParam = new HashMap<String, Object>();
            keyParam.put("coCd", coCd);
            keyParam.put("reqNo", reqNo);

            Map<String, Object> qmRow = sm22Mapper.selectQmReqForPreCheck(keyParam);
            if (qmRow == null) {
                throw new IllegalStateException("발주요청서(" + reqNo + ")가 존재하지 않거나 삭제되었습니다. 재조회 후 확인해 주세요.");
            }

            // Final Pre-Check 2: 물류상태 공통코드(CM05: LGISTSTS) 유효성 확인
            if (!lgistStsCd.isEmpty()) {
                Map<String, Object> codeParam = new HashMap<String, Object>();
                codeParam.put("lgistStsCd", lgistStsCd);
                int validCnt = sm22Mapper.selectValidLgistStsCount(codeParam);
                if (validCnt <= 0) {
                    throw new IllegalStateException("유효하지 않거나 미사용 처리된 물류상태 코드입니다. (" + lgistStsCd + ")");
                }
            }

            // Final Pre-Check 3: 실시간 DB 최신 버전(VER_NO) 재조회로 동시 수정 충돌 차단
            Map<String, Object> existingChk = sm22Mapper.selectChecklistForPreCheck(keyParam);
            long dbVerNo = (existingChk == null) ? 0L : parseLongSafe(existingChk.get("verNo"), 0L);
            if (dbVerNo != clientVerNo) {
                throw new IllegalStateException(
                        "다른 사용자가 먼저 상태를 변경하였습니다. 화면을 재조회한 뒤 다시 저장해 주세요. (요청번호: " + reqNo + ")");
            }

            // Final Pre-Check 4: 물류요청서 배송완료(LGIST_COMPL_YN = 'Y') 건은 물류상태/포장일자/발송일자/배송완료일 변경 차단
            if ("Y".equalsIgnoreCase(trimToEmpty(qmRow.get("lgistComplYn")))) {
                String dbStsCd = (existingChk != null) ? trimToEmpty(existingChk.get("lgistStsCd")) : "LGISTSTS05";
                String dbPackDt = (existingChk != null) ? trimToEmpty(existingChk.get("packDt")) : trimToEmpty(qmRow.get("legacyPackDt"));
                String dbSendDt = (existingChk != null) ? trimToEmpty(existingChk.get("sendDt")) : trimToEmpty(qmRow.get("legacySendDt"));
                String dbDlvryDt = (existingChk != null) ? trimToEmpty(existingChk.get("dlvryDt")) : trimToEmpty(qmRow.get("lgistComplDt"));

                if (!dbStsCd.equals(lgistStsCd)
                        || !dbPackDt.equals(packDt)
                        || !dbSendDt.equals(sendDt)
                        || !dbDlvryDt.equals(dlvryDt)) {
                    throw new IllegalStateException(
                            "물류요청서(" + reqNo + ")는 배송완료 처리되어 물류상태·포장일자·발송일자·배송완료일자를 변경할 수 없습니다. 완료취소 후 변경해 주세요.");
                }
            }

            Map<String, Object> saveParam = new HashMap<String, Object>();
            saveParam.put("coCd", coCd);
            saveParam.put("reqNo", reqNo);
            saveParam.put("lgistStsCd", lgistStsCd);
            saveParam.put("packDt", packDt);
            saveParam.put("sendDt", sendDt);
            saveParam.put("dlvryDt", dlvryDt);
            saveParam.put("invoiceNo", invoiceNo);
            saveParam.put("mngId", mngId);
            saveParam.put("chkRmk", chkRmk);
            saveParam.put("userId", userId);
            saveParam.put("pgmId", defaultPgmId);

            savedCount += sm22Mapper.mergeChecklist(saveParam);
        }

        return savedCount;
    }

    private String trimToEmpty(Object val) {
        return val == null ? "" : String.valueOf(val).trim();
    }

    private List<String> toStringList(Object listObj, Object fallbackSingleObj) {
        List<String> result = new ArrayList<String>();
        Object src = (listObj != null) ? listObj : fallbackSingleObj;
        if (src == null) {
            return result;
        }
        if (src instanceof List) {
            for (Object item : (List<?>) src) {
                String s = trimToEmpty(item);
                if (!s.isEmpty()) {
                    result.add(s);
                }
            }
        } else {
            String raw = trimToEmpty(src);
            if (!raw.isEmpty()) {
                for (String token : raw.split(",")) {
                    String s = token.trim();
                    if (!s.isEmpty()) {
                        result.add(s);
                    }
                }
            }
        }
        return result;
    }

    private String normalizeDate(Object val, String label, String reqNo) {
        String s = trimToEmpty(val);
        if (s.isEmpty()) {
            return "";
        }
        if (s.length() == 8 && s.matches("^\\d{8}$")) {
            s = s.substring(0, 4) + "-" + s.substring(4, 6) + "-" + s.substring(6, 8);
        }
        if (!DATE_PATTERN.matcher(s).matches()) {
            throw new IllegalArgumentException(label + " 형식이 올바르지 않습니다(YYYY-MM-DD). (요청번호: " + reqNo + ")");
        }
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        sdf.setLenient(false);
        try {
            sdf.parse(s);
        } catch (ParseException e) {
            throw new IllegalArgumentException(label + "에 유효하지 않은 날짜가 입력되었습니다(" + s + "). (요청번호: " + reqNo + ")");
        }
        return s;
    }

    private long parseLongSafe(Object val, long defaultVal) {
        if (val == null) {
            return defaultVal;
        }
        if (val instanceof Number) {
            return ((Number) val).longValue();
        }
        String s = String.valueOf(val).trim();
        if (s.isEmpty()) {
            return defaultVal;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }
}
