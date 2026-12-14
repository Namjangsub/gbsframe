package com.dksys.biz.user.cr.cr09.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dksys.biz.user.cr.cr09.mapper.CR09Mapper;
import com.dksys.biz.user.cr.cr09.service.CR09Svc;
import com.dksys.biz.user.cr.cr10.service.CR10Svc;

@Service
@Transactional(rollbackFor = Exception.class)
public class CR09SvcImpl implements CR09Svc {

    @Autowired
    private CR09Mapper cr09Mapper;

    @Autowired
    private CR10Svc cr10Svc;

    @Override
    public List<Map<String, Object>> selectLgistPlanList(Map<String, Object> paramMap) {
        return cr09Mapper.selectLgistPlanList(paramMap);
    }

    @Override
    public void updateLgistCompl(List<Map<String, Object>> paramList) throws Exception {
        cr10Svc.updateLgistCompl(toComplParamList(paramList, "Y"));
    }

    @Override
    public void cancelLgistCompl(List<Map<String, Object>> paramList) throws Exception {
        cr10Svc.updateLgistCompl(toComplParamList(paramList, "N"));
    }

    private List<Map<String, String>> toComplParamList(List<Map<String, Object>> paramList, String status) {
        List<Map<String, String>> list = new ArrayList<Map<String, String>>();
        if (paramList == null) {
            return list;
        }
        for (Map<String, Object> item : paramList) {
            Map<String, String> row = new HashMap<String, String>();
            if (item != null) {
                for (Map.Entry<String, Object> entry : item.entrySet()) {
                    row.put(entry.getKey(), entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
                }
            }
            row.put("lgistComplYn", status);
            if (row.get("pgmId") == null || row.get("pgmId").trim().isEmpty()) {
                row.put("pgmId", "CR0901M01");
            }
            list.add(row);
        }
        return list;
    }
}
