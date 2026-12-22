package org.td.demand.service;

import org.td.basic.util.PageData;
import org.td.demand.domain.DemandItem;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.dto.DemandParseVO;
import org.td.demand.dto.DemandSaveRequest;
import org.td.demand.query.DemandQuery;

import java.util.List;

public interface IDemandService {

    PageData<ProcurementDemand> queryPage(DemandQuery query);

    ProcurementDemand detail(Long id);

    Long create(DemandSaveRequest request);

    void update(Long id, DemandSaveRequest request);

    void replaceItems(Long id, List<DemandItem> items);

    /**
     * 调 AI 服务解析原文，写回明细与 structured。
     */
    DemandParseVO parse(Long id);

    void cancel(Long id);

    void delete(Long id);
}
