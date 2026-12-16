package com.billbuster.service;

import com.billbuster.dto.Dtos.*;
import com.billbuster.exception.ApiException;
import com.billbuster.model.UtilityConnection;
import com.billbuster.repository.BillRepository;
import com.billbuster.repository.ConnectionRepository;
import com.billbuster.repository.PredictionRepository;
import com.billbuster.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ConnectionService {

    private final ConnectionRepository connectionRepository;
    private final BillRepository billRepository;
    private final PredictionRepository predictionRepository;
    private final FileStorageService fileStorage;
    private final CurrentUser currentUser;

    public ConnectionService(ConnectionRepository connectionRepository, BillRepository billRepository,
                             PredictionRepository predictionRepository, FileStorageService fileStorage,
                             CurrentUser currentUser) {
        this.connectionRepository = connectionRepository;
        this.billRepository = billRepository;
        this.predictionRepository = predictionRepository;
        this.fileStorage = fileStorage;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<ConnectionResponse> list() {
        return connectionRepository.findByUserId(currentUser.get().getId())
                .stream().map(ConnectionResponse::from).toList();
    }

    @Transactional
    public ConnectionResponse create(ConnectionRequest req) {
        UtilityConnection c = new UtilityConnection();
        c.setUser(currentUser.get());
        apply(c, req);
        return ConnectionResponse.from(connectionRepository.save(c));
    }

    @Transactional
    public ConnectionResponse update(Long id, ConnectionRequest req) {
        UtilityConnection c = getOwned(id);
        apply(c, req);
        return ConnectionResponse.from(c);
    }

    /** Deletes the connection together with its bills, files and predictions. */
    @Transactional
    public void delete(Long id) {
        UtilityConnection c = getOwned(id);
        billRepository.findByConnectionIdOrderByBillMonthAsc(id)
                .forEach(b -> fileStorage.deleteQuietly(b.getFilePath()));
        billRepository.deleteAll(billRepository.findByConnectionIdOrderByBillMonthAsc(id));
        predictionRepository.deleteAll(predictionRepository.findByConnectionIdOrderByMonthDesc(id));
        connectionRepository.delete(c);
    }

    /** Finds a connection that belongs to the logged-in user, or 404. */
    @Transactional(readOnly = true)
    public UtilityConnection getOwned(Long id) {
        return connectionRepository.findByIdAndUserId(id, currentUser.get().getId())
                .orElseThrow(() -> ApiException.notFound("Connection " + id));
    }

    private void apply(UtilityConnection c, ConnectionRequest req) {
        c.setType(req.type());
        c.setConsumerNumber(req.consumerNumber());
        c.setProvider(req.provider());
        c.setNickname(req.nickname());
    }
}
