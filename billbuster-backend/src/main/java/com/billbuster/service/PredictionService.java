package com.billbuster.service;

import com.billbuster.dto.Dtos.PredictionResponse;
import com.billbuster.exception.ApiException;
import com.billbuster.integration.UsagePredictor;
import com.billbuster.model.Bill;
import com.billbuster.model.Prediction;
import com.billbuster.model.UtilityConnection;
import com.billbuster.repository.BillRepository;
import com.billbuster.repository.PredictionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class PredictionService {

    private final ConnectionService connectionService;
    private final BillRepository billRepository;
    private final PredictionRepository predictionRepository;
    private final UsagePredictor predictor;

    public PredictionService(ConnectionService connectionService, BillRepository billRepository,
                             PredictionRepository predictionRepository, UsagePredictor predictor) {
        this.connectionService = connectionService;
        this.billRepository = billRepository;
        this.predictionRepository = predictionRepository;
        this.predictor = predictor;
    }

    /** Predicts the month after the latest bill and saves the prediction. */
    @Transactional
    public PredictionResponse predictNext(Long connectionId) {
        UtilityConnection c = connectionService.getOwned(connectionId);
        List<Bill> history = billRepository.findByConnectionIdOrderByBillMonthAsc(connectionId)
                .stream().filter(b -> b.getUnits() != null).toList();
        if (history.isEmpty()) {
            throw ApiException.badRequest("Add at least one bill before asking for a prediction");
        }

        UsagePredictor.Result r = predictor.predict(history);
        LocalDate nextMonth = history.get(history.size() - 1).getBillMonth().plusMonths(1);
        predictionRepository.save(new Prediction(c, nextMonth, r.predictedUnits(), r.predictedAmount()));
        return new PredictionResponse(connectionId, nextMonth, r.predictedUnits(), r.predictedAmount(), r.method());
    }
}
