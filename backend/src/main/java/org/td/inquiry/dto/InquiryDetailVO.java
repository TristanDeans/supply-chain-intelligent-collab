package org.td.inquiry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.demand.domain.DemandItem;
import org.td.inquiry.domain.Inquiry;

import java.util.List;

@Data
@Schema(description = "询价详情")
public class InquiryDetailVO {

    private Inquiry inquiry;

    private String demandNo;

    private String demandTitle;

    private List<DemandItem> items;

    private List<InquiryInviteVO> suppliers;

    private Integer totalCount;

    private Integer respondedCount;
}
