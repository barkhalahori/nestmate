package com.nestmate.notification_service.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationConsumer.class);

    @KafkaListener(topics = "listing-created", groupId="notification-group")
    public void handleNewListing(String message){
        log.info("Notification received: {}", message);

        //Later: send real email/SMS here
    }
}
