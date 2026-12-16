package com.billbuster.controller;

import com.billbuster.dto.Dtos.*;
import com.billbuster.service.BillService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/bills")
public class BillController {

    private final BillService billService;

    public BillController(BillService billService) {
        this.billService = billService;
    }

    /** GET /api/bills or GET /api/bills?connectionId=1 */
    @GetMapping
    public List<BillResponse> list(@RequestParam(required = false) Long connectionId) {
        return billService.list(connectionId);
    }

    @GetMapping("/{id}")
    public BillResponse get(@PathVariable Long id) {
        return billService.get(id);
    }

    /** Manual entry */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BillResponse create(@Valid @RequestBody BillRequest req) {
        return billService.create(req);
    }

    /** Upload a photo/PDF: form-data with "connectionId" and "file" */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public UploadResponse upload(@RequestParam Long connectionId, @RequestParam("file") MultipartFile file) {
        return billService.upload(connectionId, file);
    }

    @PutMapping("/{id}")
    public BillResponse update(@PathVariable Long id, @Valid @RequestBody BillRequest req) {
        return billService.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        billService.delete(id);
    }
}
