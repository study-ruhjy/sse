package com.ruhjy.sse.phase2;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Redis Pub/Sub을 통해 알림을 인스턴스 간에 브로드캐스트한다.
 *
 * 동작 흐름:
 * 1. publish(): 알림을 JSON으로 직렬화하여 Redis 채널에 발행
 * 2. 모든 인스턴스의 onMessage()가 호출됨
 * 3. JSON을 Notification으로 역직렬화하여 SseConnectionManager.send() 호출
 *
 * 이렇게 하면 8080 인스턴스에서 보낸 알림이
 * 8081 인스턴스에 연결된 사용자에게도 전달된다.
 */
@Component
public class RedisNotificationBroadcaster implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(RedisNotificationBroadcaster.class);
    private static final String CHANNEL = "notifications";

    private final StringRedisTemplate redisTemplate;
    private final RedisMessageListenerContainer listenerContainer;
    private final SseConnectionManager connectionManager;
    private final ObjectMapper objectMapper;

    public RedisNotificationBroadcaster(StringRedisTemplate redisTemplate,
                                         RedisMessageListenerContainer listenerContainer,
                                         SseConnectionManager connectionManager,
                                         ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.listenerContainer = listenerContainer;
        this.connectionManager = connectionManager;
        this.objectMapper = objectMapper;
    }

    /** 앱 시작 시 Redis 채널을 구독한다. */
    @PostConstruct
    public void subscribe() {
        listenerContainer.addMessageListener(this, new ChannelTopic(CHANNEL));
    }

    /** 알림을 Redis 채널에 발행한다. 모든 인스턴스가 수신하게 된다. */
    public void publish(Notification notification) {
        try {
            String json = objectMapper.writeValueAsString(notification);
            log.info("Redis에 발행: {}", json);
            redisTemplate.convertAndSend(CHANNEL, json);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("알림 직렬화 실패", e);
        }
    }

    /** Redis에서 메시지를 수신하면 해당 userId의 SSE 연결로 전송한다. */
    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String json = new String(message.getBody());
            log.info("Redis에서 수신: {}", json);
            Notification notification = objectMapper.readValue(json, Notification.class);
            log.info("userId={} 에게 SSE 전송 시도, emitter 존재: {}",
                    notification.userId(), connectionManager.get(notification.userId()) != null);
            connectionManager.send(notification.userId(), notification);
        } catch (JsonProcessingException e) {
            log.error("역직렬화 실패", e);
        }
    }
}
