package org.connecthub.friendship.request;

import org.connecthub.friendship.dto.IncomingRequestDetails;
import org.connecthub.friendship.dto.OutgoingRequestDetails;

import org.connecthub.common.Page;
import org.connecthub.common.PageRequest;

import org.connecthub.friendship.dto.FriendRequestInput;
import org.connecthub.friendship.dto.IncomingRequest;
import org.connecthub.friendship.dto.OutgoingRequest;
import org.connecthub.friendship.dto.SentRequest;

import java.util.List;

public interface Requests {
    /** Повторная отправка тому же получателю возвращает ID уже открытой заявки. */
    SentRequest send(String actorId, FriendRequestInput request);

    /** Возвращает только входящие заявки текущего пользователя со статусом pending. */
    List<IncomingRequest> incoming(String actorId);

    List<OutgoingRequest> outgoing(String actorId);

    void accept(String actorId, String requestId);
    void reject(String actorId, String requestId);
    void cancel(String actorId, String requestId);

    Page<IncomingRequestDetails> incoming(String actorId, PageRequest page);
    Page<OutgoingRequestDetails> outgoing(String actorId, PageRequest page, String status);
}