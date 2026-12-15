package com.dksys.biz.user.cr.cr10.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.springframework.web.multipart.MultipartHttpServletRequest;

public interface CR10Svc {

  int selectLgistReqPageCount(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistReqPageList(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistReqList(Map<String, String> paramMap);

  List<Map<String, String>> selectSelesCdList(Map<String, String> paramMap);

  List<Map<String, String>> selectSelesCdViewList(Map<String, String> paramMap);

  Map<String, String> selectLgistMastInfo(Map<String, String> paramMap);
  
  Map<String, String> selectDefaultLgistLocation(Map<String, String> paramMap);
  
  Map<String, String> selectDefaultTrnsDiv(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistHistoryList(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistAppList(Map<String, String> paramMap);

  String selectLgistAppCount(Map<String, String> paramMap);

  Map<String, String> insertLgistMast(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

  int updateLgistMast(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

  int deleteLgistMast(Map<String, String> paramMap) throws Exception;

  int updateTodoAppConfirm(Map<String, String> paramMap) throws Exception;

  List<Map<String, String>> selectLgistItemList(Map<String, String> paramMap);

  Map<String, Object> checkLgistItemImage(Map<String, String> paramMap);

  int updateLgistlistImage(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws IOException;

  List<Map<String, String>> selectLgistPartList(Map<String, String> paramMap);

  int updatePartListImage(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws IOException;
  
  int updateLgistCompl(List<Map<String, String>> paramList) throws Exception;

  int updateLgistCost(List<Map<String, String>> paramList) throws Exception;

  Map<String, Object> updateLgistCostClose(Map<String, Object> paramMap) throws Exception;

  int saveLgistComplWithFiles(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

  int saveLgistCostWithFiles(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

  int saveLgistFiles(Map<String, String> paramMap, MultipartHttpServletRequest mRequest) throws Exception;

  List<Map<String, String>> selectLgistItemPartList(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistReqMapList(Map<String, String> paramMap);

  List<Map<String, Object>> selectLgistComplBudgetList(Map<String, Object> paramMap);

  List<Map<String, Object>> selectOrdrsLgistCostSummary(Map<String, String> paramMap);

  List<Map<String, Object>> selectOrdrsLgistCostDetail(Map<String, String> paramMap);

  List<Map<String, Object>> selectOrdrsLgistTargetDetail(Map<String, String> paramMap);

}