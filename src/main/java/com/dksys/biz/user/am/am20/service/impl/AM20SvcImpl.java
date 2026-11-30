package com.dksys.biz.user.am.am20.service.impl;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dksys.biz.user.am.am11.mapper.AM11Mapper;
import com.dksys.biz.user.am.am20.mapper.AM20Mapper;
import com.dksys.biz.user.am.am20.service.AM20Svc;

@Service
@Transactional(rollbackFor = Exception.class)
public class AM20SvcImpl implements AM20Svc {

    @Autowired
    private AM20Mapper am20Mapper;

    @Autowired
    private AM11Mapper am11Mapper;

    private void preparePaging(Map<String, Object> paramMap) {
        int pageNo = 1;
        int recordCnt = 20;

        if (paramMap.get("pageNo") != null) {
            try {
                pageNo = Integer.parseInt(String.valueOf(paramMap.get("pageNo")));
            } catch (NumberFormatException ignored) {}
        }
        if (paramMap.get("recordCnt") != null) {
            try {
                recordCnt = Integer.parseInt(String.valueOf(paramMap.get("recordCnt")));
            } catch (NumberFormatException ignored) {}
        }

        int firstIndex = (pageNo - 1) * recordCnt + 1;
        int lastIndex = pageNo * recordCnt;

        paramMap.put("firstIndex", firstIndex);
        paramMap.put("lastIndex", lastIndex);
    }

    @Override
    public int selectInboxCount(Map<String, Object> paramMap) {
        return am20Mapper.selectInboxCount(paramMap);
    }

    @Override
    public List<Map<String, Object>> selectInboxList(Map<String, Object> paramMap) {
        preparePaging(paramMap);
        return am20Mapper.selectInboxList(paramMap);
    }

    @Override
    public int selectProgressCount(Map<String, Object> paramMap) {
        return am20Mapper.selectProgressCount(paramMap);
    }

    @Override
    public List<Map<String, Object>> selectProgressList(Map<String, Object> paramMap) {
        preparePaging(paramMap);
        return am20Mapper.selectProgressList(paramMap);
    }

    @Override
    public int selectDraftedCount(Map<String, Object> paramMap) {
        return am20Mapper.selectDraftedCount(paramMap);
    }

    @Override
    public List<Map<String, Object>> selectDraftedList(Map<String, Object> paramMap) {
        preparePaging(paramMap);
        return am20Mapper.selectDraftedList(paramMap);
    }

    @Override
    public int selectCompletedCount(Map<String, Object> paramMap) {
        return am20Mapper.selectCompletedCount(paramMap);
    }

    @Override
    public List<Map<String, Object>> selectCompletedList(Map<String, Object> paramMap) {
        preparePaging(paramMap);
        return am20Mapper.selectCompletedList(paramMap);
    }

    @Override
    public int selectRejectedCount(Map<String, Object> paramMap) {
        return am20Mapper.selectRejectedCount(paramMap);
    }

    @Override
    public List<Map<String, Object>> selectRejectedList(Map<String, Object> paramMap) {
        preparePaging(paramMap);
        return am20Mapper.selectRejectedList(paramMap);
    }

    @Override
    public int selectReferencedCount(Map<String, Object> paramMap) {
        return am20Mapper.selectReferencedCount(paramMap);
    }

    @Override
    public List<Map<String, Object>> selectReferencedList(Map<String, Object> paramMap) {
        preparePaging(paramMap);
        return am20Mapper.selectReferencedList(paramMap);
    }

    @Override
    public int selectTempCount(Map<String, Object> paramMap) {
        return am20Mapper.selectTempCount(paramMap);
    }

    @Override
    public List<Map<String, Object>> selectTempList(Map<String, Object> paramMap) {
        preparePaging(paramMap);
        return am20Mapper.selectTempList(paramMap);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> selectApprovalProgress(Map<String, Object> paramMap) {
        Map<String, Object> response = new HashMap<>();
        String docId = paramMap != null && paramMap.get("docId") != null ? String.valueOf(paramMap.get("docId")).trim() : "";
        String userId = paramMap != null && paramMap.get("userId") != null ? String.valueOf(paramMap.get("userId")).trim() : "";
        if (docId.isEmpty()) {
            response.put("resultCode", "400");
            response.put("resultMessage", "문서 ID가 누락되었습니다.");
            return response;
        }

        Map<String, Object> docParam = new HashMap<>();
        docParam.put("docId", docId);
        Map<String, Object> docInfo = am11Mapper.selectApprovalDocInfo(docParam);
        if (docInfo == null || docInfo.isEmpty()) {
            response.put("resultCode", "404");
            response.put("resultMessage", "해당 결재문서가 존재하지 않습니다.");
            return response;
        }

        List<Map<String, Object>> lineList = am11Mapper.selectApprovalLineList(docParam);
        if (!isAuthorizedProgressViewer(userId, docInfo, lineList)) {
            response.put("resultCode", "403");
            response.put("resultMessage", "해당 결재문서에 대한 열람 권한이 없습니다.");
            return response;
        }

        Map<String, Object> progress = new HashMap<>();
        progress.put("amAppliedYn", "Y");
        progress.put("docId", docInfo.get("docId"));
        progress.put("docNo", docInfo.get("docNo"));
        progress.put("docStatus", docInfo.get("docStatus"));
        progress.put("docStatusNm", docInfo.get("docStatusNm"));
        progress.put("formNm", docInfo.get("formNm"));
        progress.put("docTitle", docInfo.get("docTitle"));
        progress.put("draUserId", docInfo.get("draUserId"));
        progress.put("draUserNm", docInfo.get("draUserNm"));
        progress.put("draDeptNm", docInfo.get("draDeptNm"));
        progress.put("draftDt", docInfo.get("draftDt"));
        progress.put("completeDt", docInfo.get("completeDt"));
        progress.put("currApproverId", docInfo.get("currApproverId"));
        progress.put("currApproverNm", docInfo.get("currApproverNm"));
        progress.put("lineList", lineList != null ? lineList : Collections.emptyList());

        response.put("resultCode", "200");
        response.put("result", progress);
        return response;
    }

    private boolean isAuthorizedProgressViewer(String userId, Map<String, Object> docInfo, List<Map<String, Object>> lineList) {
        if (userId == null || userId.isEmpty() || docInfo == null) return false;
        if (userId.equals(docInfo.get("draUserId"))) return true;

        if (lineList != null) {
            for (Map<String, Object> line : lineList) {
                Object approverId = line.get("approverId");
                if (userId.equals(approverId)) return true;
                if (approverId != null) {
                    Map<String, Object> delegParam = new HashMap<>();
                    delegParam.put("originUserId", approverId);
                    delegParam.put("delegateUserId", userId);
                    if (am11Mapper.selectActiveDelegation(delegParam) != null) {
                        return true;
                    }
                }
            }
        }

        String authInfo = am11Mapper.selectUserAuthInfo(userId);
        return authInfo != null && (authInfo.contains("AUTH001") || authInfo.contains("ADMIN"));
    }
}
