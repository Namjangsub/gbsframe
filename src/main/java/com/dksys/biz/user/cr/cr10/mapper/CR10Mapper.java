package com.dksys.biz.user.cr.cr10.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CR10Mapper {

  int selectLgistReqPageCount(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistReqPageList(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistReqList(Map<String, String> paramMap);

  List<Map<String, String>> selectSelesCdList(Map<String, Object> paramMap);

  List<Map<String, String>> selectSelesCdViewList(Map<String, String> paramMap);

  List<Map<String, String>> selectTodoAppReqList(Map<String, String> paramMap);

  Map<String, String> selectLgistMastInfo(Map<String, String> paramMap);

  Map<String, String> selectDefaultLgistLocation(Map<String, String> paramMap);

  Map<String, String> selectDefaultTrnsDiv(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistHistoryList(Map<String, String> paramMap);

  String selectLgistAppCount(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistAppList(Map<String, String> paramMap);

  String selectLgistNoNext(Map<String, String> paramMap);

  int selectTodoAppCount(Map<String, String> paramMap);

  int selectTodoAppSanctnSn(Map<String, String> paramMap);

  int selectApprovalLockCntByFileTrgtKey(Map<String, String> paramMap);

  int insertLgistMast(Map<String, String> paramMap);

  int updateLgistMast(Map<String, String> paramMap);

  int deleteLgistMast(Map<String, String> paramMap);

  int deleteLgistDetailAll(Map<String, String> paramMap);

  int deleteLgistDetail(Map<String, String> paramMap);

  int updateLgistDetail(Map<String, String> paramMap);

  int insertLgistDetail(Map<String, String> paramMap);

  int insertTodoAppList(Map<String, String> paramMap);

  int updateLgistMastTodoApp(Map<String, String> paramMap);

  int updateTodoAppConfirm(Map<String, String> paramMap);

  int deleteTodoDetail(Map<String, String> paramMap);

  int mergeLgistItemImageDetail(Map<String, String> paramMap);
  
  int deleteLgistItemImageDetail(Map<String, String> paramMap);

  int deleteLgistItemDetailAll(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistItemList(Map<String, String> paramMap);

  Map<String, Object> checkLgistItemImage(Map<String, String> paramMap);

  Map<String, Object> selectLgistItemListImage(Map<String, Object> p);
  
  int mergeLgistPartImageDetail(Map<String, String> paramMap);
  
  int deleteLgistPartImageDetail(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistPartList(Map<String, String> paramMap);

  Map<String, Object> selectLgistPartListImage(Map<String, Object> p);

  int updateLgistCompl(Map<String, String> param);

  int updateLgistCost(Map<String, String> param);

  Map<String, Object> selectLgistLockStatus(Map<String, String> param);

  List<Map<String, Object>> selectLgistListForCostClose(Map<String, Object> param);

  int updateLgistCostClose(Map<String, String> param);

  List<Map<String, Object>> selectSm22SyncTargetsByLgistNo(Map<String, String> param);

  int syncSm22ChecklistOnLgistCompl(Map<String, String> param);

  int deleteLgistPartDetailAll(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistItemPartList(Map<String, String> paramMap);

  Map<String, Object> selectLgistItemPartListImage(Map<String, Object> p);

  int mergeLgistItemPartDetail(Map<String, String> paramMap);

  int deleteLgistItemPartImageDetail(Map<String, String> paramMap);

  int deleteLgistItemPartDetailAll(Map<String, String> paramMap);

  List<Map<String, String>> selectLgistReqMapList(Map<String, String> paramMap);

  int deleteLgistReqMapAll(Map<String, String> paramMap);

  int insertLgistReqMap(Map<String, Object> paramMap);

  Map<String, String> selectQmReqMetaForLgist(Map<String, String> paramMap);

  String selectSpecrts03UserIds();

  String selectDefaultLgistFileFolderCd();

  List<Map<String, Object>> selectLgistComplBudgetList(Map<String, Object> paramMap);

  List<Map<String, Object>> selectOrdrsLgistCostSummary(Map<String, String> paramMap);

  List<Map<String, Object>> selectOrdrsLgistCostDetail(Map<String, String> paramMap);

  List<Map<String, Object>> selectOrdrsLgistTargetDetail(Map<String, String> paramMap);

}
