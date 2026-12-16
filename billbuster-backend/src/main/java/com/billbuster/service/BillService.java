package com.billbuster.service;

import com.billbuster.dto.Dtos.*;
import com.billbuster.exception.ApiException;
import com.billbuster.integration.BillExtractor;
import com.billbuster.integration.BillExtractor.ExtractedBill;
import com.billbuster.model.Bill;
import com.billbuster.model.Enums.BillSource;
import com.billbuster.model.UtilityConnection;
import com.billbuster.model.User;
import com.billbuster.repository.BillRepository;
import com.billbuster.security.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class BillService {

    private static final Logger log = LoggerFactory.getLogger(BillService.class);

    private final BillRepository billRepository;
    private final ConnectionService connectionService;
    private final FileStorageService fileStorage;
    private final BillExtractor billExtractor;
    private final SmartCheckService smartChecks;
    private final CurrentUser currentUser;

    public BillService(BillRepository billRepository, ConnectionService connectionService,
                       FileStorageService fileStorage, BillExtractor billExtractor,
                       SmartCheckService smartChecks, CurrentUser currentUser) {
        this.billRepository = billRepository;
        this.connectionService = connectionService;
        this.fileStorage = fileStorage;
        this.billExtractor = billExtractor;
        this.smartChecks = smartChecks;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<BillResponse> list(Long connectionId) {
        if (connectionId != null) {
            connectionService.getOwned(connectionId);   // ownership check
            return billRepository.findByConnectionIdOrderByBillMonthAsc(connectionId)
                    .stream().map(BillResponse::from).toList();
        }
        return billRepository.findByConnectionUserIdOrderByBillMonthDesc(currentUser.get().getId())
                .stream().map(BillResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BillResponse get(Long id) {
        return BillResponse.from(getOwned(id));
    }

    /** Manual entry. */
    @Transactional
    public BillResponse create(BillRequest req) {
        UtilityConnection c = connectionService.getOwned(req.connectionId());
        Bill bill = new Bill();
        bill.setConnection(c);
        bill.setSource(BillSource.MANUAL);
        apply(bill, req);
        billRepository.save(bill);
        smartChecks.afterBillSaved(bill);
        return BillResponse.from(bill);
    }

    /** Edit a bill, e.g. to correct what OCR read. */
    @Transactional
    public BillResponse update(Long id, BillRequest req) {
        Bill bill = getOwned(id);
        UtilityConnection c = connectionService.getOwned(req.connectionId());
        bill.setConnection(c);
        apply(bill, req);
        smartChecks.afterBillSaved(bill);
        return BillResponse.from(bill);
    }

    @Transactional
    public void delete(Long id) {
        Bill bill = getOwned(id);
        fileStorage.deleteQuietly(bill.getFilePath());
        billRepository.delete(bill);
    }

    /** Upload a bill photo/PDF: save it, run OCR (Member 3), save what was read. */
    @Transactional
    public UploadResponse upload(Long connectionId, MultipartFile file) {
        User user = currentUser.get();
        UtilityConnection c = connectionService.getOwned(connectionId);
        Path saved = fileStorage.save(file, user.getId());

        ExtractedBill data;
        try {
            data = billExtractor.extract(saved);
            if (data == null) data = ExtractedBill.empty();
        } catch (Exception e) {
            log.warn("OCR failed for {}: {}", saved, e.getMessage());
            data = ExtractedBill.empty();
        }

        Bill bill = new Bill();
        bill.setConnection(c);
        bill.setSource(BillSource.OCR);
        bill.setFilePath(saved.toString());
        bill.setBillMonth(firstOfMonth(data.billMonth() != null ? data.billMonth() : LocalDate.now()));
        bill.setUnits(data.units());
        bill.setAmount(data.amount());
        bill.setPrevReading(data.prevReading());
        bill.setCurrReading(data.currReading());
        bill.setDueDate(data.dueDate());
        if (bill.getUnits() == null && data.prevReading() != null && data.currReading() != null) {
            bill.setUnits(data.currReading() - data.prevReading());
        }
        billRepository.save(bill);

        List<String> missing = new ArrayList<>();
        if (data.billMonth() == null) missing.add("billMonth");
        if (bill.getUnits() == null) missing.add("units");
        if (bill.getAmount() == null) missing.add("amount");
        if (bill.getDueDate() == null) missing.add("dueDate");

        if (bill.getUnits() != null) smartChecks.afterBillSaved(bill);
        return new UploadResponse(BillResponse.from(bill), !missing.isEmpty(), missing);
    }

    private Bill getOwned(Long id) {
        return billRepository.findByIdAndConnectionUserId(id, currentUser.get().getId())
                .orElseThrow(() -> ApiException.notFound("Bill " + id));
    }

    private void apply(Bill bill, BillRequest req) {
        if (req.prevReading() != null && req.currReading() != null && req.currReading() < req.prevReading()) {
            throw ApiException.badRequest("Current reading cannot be less than previous reading");
        }
        bill.setBillMonth(firstOfMonth(req.billMonth()));
        bill.setUnits(req.units());
        bill.setAmount(req.amount());
        bill.setPrevReading(req.prevReading());
        bill.setCurrReading(req.currReading());
        bill.setDueDate(req.dueDate());
    }

    static LocalDate firstOfMonth(LocalDate d) {
        return d.withDayOfMonth(1);
    }
}
