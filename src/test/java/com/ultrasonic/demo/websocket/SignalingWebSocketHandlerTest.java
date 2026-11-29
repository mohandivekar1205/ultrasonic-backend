package com.ultrasonic.demo.websocket;

import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

class SignalingWebSocketHandlerTest {

    @Test
    void userRegisterAndCallInvite_routesInviteToRegisteredTargetUser() throws Exception {
        SignalingWebSocketHandler handler = new SignalingWebSocketHandler();

        WebSocketSession callerSession = mock(WebSocketSession.class);
        when(callerSession.getId()).thenReturn("caller-ws-1");

        WebSocketSession calleeSession = mock(WebSocketSession.class);
        when(calleeSession.getId()).thenReturn("callee-ws-1");
        when(calleeSession.isOpen()).thenReturn(true);

        handler.handleTextMessage(calleeSession, new TextMessage(
                "{\"type\":\"USER_REGISTER\",\"userId\":\"user-callee\"}"
        ));

        handler.handleTextMessage(callerSession, new TextMessage(
                "{\"type\":\"CALL_INVITE\",\"userId\":\"user-caller\",\"targetUserId\":\"user-callee\",\"payload\":{\"callId\":\"c1\",\"callType\":\"video\"}}"
        ));

        verify(calleeSession, times(1)).sendMessage(argThat(msg ->
                msg.getPayload().toString().contains("CALL_INVITE")
                        && msg.getPayload().toString().contains("\"c1\"")
        ));

        handler.afterConnectionClosed(calleeSession, CloseStatus.NORMAL);
        handler.afterConnectionClosed(callerSession, CloseStatus.NORMAL);
    }

    @Test
    void joinAndCallOffer_forwardsOfferToPeerInCallRoom() throws Exception {
        SignalingWebSocketHandler handler = new SignalingWebSocketHandler();

        WebSocketSession s1 = mock(WebSocketSession.class);
        when(s1.getId()).thenReturn("ws-peer-1");
        when(s1.isOpen()).thenReturn(true);

        WebSocketSession s2 = mock(WebSocketSession.class);
        when(s2.getId()).thenReturn("ws-peer-2");
        when(s2.isOpen()).thenReturn(true);

        handler.handleTextMessage(s1, new TextMessage("{\"type\":\"JOIN\",\"roomId\":\"call:room-1\"}"));
        handler.handleTextMessage(s2, new TextMessage("{\"type\":\"JOIN\",\"roomId\":\"call:room-1\"}"));

        handler.handleTextMessage(s1, new TextMessage(
                "{\"type\":\"CALL_OFFER\",\"roomId\":\"call:room-1\",\"targetId\":\"ws-peer-2\",\"payload\":{\"sdp\":\"fake\"}}"
        ));

        verify(s2, atLeastOnce()).sendMessage(argThat(msg ->
                msg.getPayload().toString().contains("CALL_OFFER")
                        && msg.getPayload().toString().contains("ws-peer-1")
        ));

        handler.afterConnectionClosed(s1, CloseStatus.NORMAL);
        handler.afterConnectionClosed(s2, CloseStatus.NORMAL);
    }
}
