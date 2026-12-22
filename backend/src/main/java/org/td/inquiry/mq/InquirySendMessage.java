package org.td.inquiry.mq;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 询价邀请发信消息：inquiryId + supplierId 幂等，监听端按库里的当前状态决定是否真发。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InquirySendMessage implements Serializable {

    private Long inquiryId;

    private Long supplierId;
}
