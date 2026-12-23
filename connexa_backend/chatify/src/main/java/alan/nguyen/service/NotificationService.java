package alan.nguyen.service;

import alan.nguyen.common.NortificationType;
import alan.nguyen.dto.PageResponseDTO;
import alan.nguyen.dto.connexa.nortification.*;
import alan.nguyen.entity.Notification;
import alan.nguyen.entity.User;
import alan.nguyen.repository.NotificationRepo;
import alan.nguyen.repository.UserRepo;
import alan.nguyen.websocket.NotificationConnectionRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.hibernate.orm.panache.PanacheQuery;
import io.quarkus.panache.common.Page;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.transaction.Transactional.TxType;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import com.fasterxml.jackson.databind.node.ObjectNode;


import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class NotificationService {

    @Inject
    UserRepo userRepo;
    @Inject
    private NotificationRepo notiRepo;

    @Inject
    Event<NotificationCreatedEvent> notificationEvent;

    @Inject
    NotificationConnectionRegistry notificationRegistry;

    @Inject
    ObjectMapper objectMapper;

    public PageResponseDTO<Notification> getNotifications(UUID currentUserId, int page, int size) {

        int pageIndex = Math.max(0, page);
        int pageSize = Math.min(Math.max(1, size), 50);

        Page pageable = Page.of(pageIndex, pageSize);
        PanacheQuery<Notification> query = notiRepo.getNotification(currentUserId, pageable);

        List<Notification> items = query.stream().toList();

        return PageResponseDTO.of(items, query.page().index, query.page().size, query.count(), query.pageCount());
    }

    @Transactional
    public Notification createNortification(UUID currentUserId, NotificationDTO dto) {
        User author = userRepo.findByIdOptional(dto.actor_id)
                .orElseThrow(() -> new NotFoundException("User not found."));
        User receriver = userRepo.findByIdOptional(dto.receiver_id)
                .orElseThrow(() -> new NotFoundException("User not found."));
        if (!currentUserId.equals(author.getId())){
            throw new ForbiddenException("You are not allowed to perform this action.");
        }

        Notification notification = new Notification();
        notification.setReceiver_id(dto.receiver_id);
        notification.setActor_id(dto.actor_id);
        notification.setType(dto.type);
        notification.setPost_id(dto.post_id);
        notification.setComment_id(dto.comment_id);
        notification.set_read(false);
        notification.setCreated_at(LocalDateTime.now());

        notiRepo.persist(notification);
        return notification;
    }

    @Transactional
    public Notification updateNortification(UUID currentUserId, UpdateNotificationDTO dto) {
        Notification notification = notiRepo.findByIdOptional(dto.nortificationId)
                .orElseThrow(() -> new NotFoundException("Nortification not found."));
        if(!currentUserId.equals(notification.getReceiver_id())){
            throw new ForbiddenException("You are not allowed to perform this action.");
        }
        notification.set_read(dto.isRead);
        return notification;
    }

    @Transactional
    public List<Notification> deleteNortifications(UUID currentUserId, DeleteNotificationDTO dto) {
        List<Notification> result = new ArrayList<>();
        for (UUID targetId : dto.target) {

            Notification notification = notiRepo.findByIdOptional(targetId)
                    .orElseThrow(() ->
                            new NotFoundException("Nortification not found.")
                    );

            if (!currentUserId.equals(notification.getReceiver_id())) {
                throw new ForbiddenException(
                        "You are not allowed to perform this action."
                );
            }
            result.add(notification);
            notiRepo.delete(notification);
        }
        return result;
    }


    @Transactional
    public void notifyUser(
            UUID receiverId,
            UUID actorId,
            NortificationType type,
            UUID postId,
            UUID commentId
    ) {
        // Không tự thông báo cho chính mình
        if (receiverId.equals(actorId)) {
            return;
        }

        Notification notification = new Notification();

        notification.setReceiver_id(receiverId);
        notification.setActor_id(actorId);
        notification.setType(type);
        notification.setPost_id(postId);
        notification.setComment_id(commentId);
        notification.set_read(false);
        notification.setCreated_at(LocalDateTime.now());

        // Lưu database
        notiRepo.persistAndFlush(notification);

        try {
            ObjectNode message = objectMapper.createObjectNode();

            message.put("type", "NOTIFICATION");
            message.set(
                    "data",
                    objectMapper.valueToTree(notification)
            );

            notificationRegistry.sendToUser(
                    receiverId,
                    objectMapper.writeValueAsString(message)
            );

        } catch (Exception e) {
            System.err.println(
                    "Cannot broadcast notification: " + e.getMessage()
            );
        }
    }

    @Transactional
    public void createRealtimeNotification(
            UUID receiverId,
            UUID actorId,
            NortificationType type,
            UUID postId,
            UUID commentId
    ) {

        // Không thông báo cho chính mình
        if (receiverId.equals(actorId)) {
            return;
        }

        User actor = userRepo.findByIdOptional(actorId)
                .orElseThrow(() ->
                        new NotFoundException("Actor not found")
                );

        userRepo.findByIdOptional(receiverId)
                .orElseThrow(() ->
                        new NotFoundException("Receiver not found")
                );

        Notification notification = new Notification();

        notification.setReceiver_id(receiverId);
        notification.setActor_id(actorId);
        notification.setType(type);
        notification.setPost_id(postId);
        notification.setComment_id(commentId);
        notification.set_read(false);
        notification.setCreated_at(LocalDateTime.now());

        notiRepo.persist(notification);

        NotificationRealtimeDTO dto =
                new NotificationRealtimeDTO();

        dto.setId(notification.getId());
        dto.setActorId(actorId);
        dto.setActorName(actor.getUsername());
        dto.setActorAvatar(actor.getAvatar_url());
        dto.setType(type);
        dto.setPostId(postId);
        dto.setCommentId(commentId);
        dto.setRead(false);
        dto.setCreatedAt(notification.getCreated_at());

//        notificationEvent.fire(
//                new NotificationCreatedEvent(
//                        receiverId,
//                        dto
//                )
//        );
    }

    /**
     * Lưu cảnh báo chính sách trong transaction độc lập. Không dùng notifyUser vì
     * cảnh báo được gửi cho chính tác giả, còn notifyUser cố ý bỏ qua self-notification.
     */
    @Transactional(value = TxType.REQUIRES_NEW)
    public void notifyContentPolicyViolation(UUID receiverId, UUID actorId, String message) {
        User actor = userRepo.findByIdOptional(actorId)
                .orElseThrow(() -> new NotFoundException("Actor not found"));
        userRepo.findByIdOptional(receiverId)
                .orElseThrow(() -> new NotFoundException("Receiver not found"));

        Notification notification = new Notification();
        notification.setReceiver_id(receiverId);
        notification.setActor_id(actorId);
        notification.setType(NortificationType.SYSTEM_WARNING);
        notification.setMessage(message);
        notification.set_read(false);
        notification.setCreated_at(LocalDateTime.now());
        notiRepo.persist(notification);

        NotificationRealtimeDTO realtime = new NotificationRealtimeDTO();
        realtime.setId(notification.getId());
        realtime.setActorId(actorId);
        realtime.setActorName(actor.getUsername());
        realtime.setActorAvatar(actor.getAvatar_url());
        realtime.setType(NortificationType.SYSTEM_WARNING);
        realtime.setMessage(message);
        realtime.setRead(false);
        realtime.setCreatedAt(notification.getCreated_at());
        notificationEvent.fire(new NotificationCreatedEvent(receiverId, realtime));
    }
}
