package com.billbuster.service;

import com.billbuster.dto.Dtos.AlertResponse;
import com.billbuster.exception.ApiException;
import com.billbuster.model.Alert;
import com.billbuster.repository.AlertRepository;
import com.billbuster.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AlertService {

    private final AlertRepository alertRepository;
    private final CurrentUser currentUser;

    public AlertService(AlertRepository alertRepository, CurrentUser currentUser) {
        this.alertRepository = alertRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> list() {
        return alertRepository.findByUserIdOrderByCreatedAtDesc(currentUser.get().getId())
                .stream().map(AlertResponse::from).toList();
    }

    @Transactional
    public AlertResponse markRead(Long id) {
        Alert a = alertRepository.findByIdAndUserId(id, currentUser.get().getId())
                .orElseThrow(() -> ApiException.notFound("Alert " + id));
        a.setRead(true);
        return AlertResponse.from(a);
    }

    @Transactional
    public void markAllRead() {
        alertRepository.findByUserIdOrderByCreatedAtDesc(currentUser.get().getId())
                .forEach(a -> a.setRead(true));
    }
}
