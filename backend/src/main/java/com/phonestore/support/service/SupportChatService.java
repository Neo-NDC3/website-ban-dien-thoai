package com.phonestore.support.service;

import java.util.List;

import com.phonestore.support.dto.SupportMessageRequest;
import com.phonestore.support.dto.SupportMessageResponse;
import com.phonestore.support.dto.SupportThreadResponse;

public interface SupportChatService {

    List<SupportMessageResponse> getMyMessages(String userEmail);

    SupportMessageResponse sendCustomerMessage(String userEmail, SupportMessageRequest request);

    List<SupportThreadResponse> getAdminThreads(String staffEmail);

    List<SupportMessageResponse> getThreadMessages(String staffEmail, Long customerId);

    SupportMessageResponse sendAdminReply(String staffEmail, Long customerId, SupportMessageRequest request);
}
