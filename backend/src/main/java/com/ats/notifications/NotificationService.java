package com.ats.notifications;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** On-site notices. Email or SMS can be added here once the team picks a provider. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repository;

    public void notifyTeam(String title, String body, String link) {
        repository.save(Notification.builder().title(title).body(body).link(link).build());
    }

    public void notifyUser(Long userId, String title, String body, String link) {
        repository.save(Notification.builder().userId(userId).title(title).body(body).link(link).build());
    }

    public List<Notification> forUser(Long userId) {
        return repository.findTop20ByUserIdOrderByIdDesc(userId);
    }

    public List<Notification> forTeam() {
        return repository.findTop30ByUserIdIsNullOrderByIdDesc();
    }

    @Transactional
    public void markRead(Long userId) {
        List<Notification> unread = userId == null
            ? repository.findByUserIdIsNullAndReadAtIsNull()
            : repository.findByUserIdAndReadAtIsNull(userId);
        unread.forEach(n -> n.setReadAt(LocalDateTime.now()));
        repository.saveAll(unread);
    }
}
