package com.billbuster.controller;

import com.billbuster.dto.Dtos.*;
import com.billbuster.service.ConnectionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/connections")
public class ConnectionController {

    private final ConnectionService connectionService;

    public ConnectionController(ConnectionService connectionService) {
        this.connectionService = connectionService;
    }

    @GetMapping
    public List<ConnectionResponse> list() {
        return connectionService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConnectionResponse create(@Valid @RequestBody ConnectionRequest req) {
        return connectionService.create(req);
    }

    @PutMapping("/{id}")
    public ConnectionResponse update(@PathVariable Long id, @Valid @RequestBody ConnectionRequest req) {
        return connectionService.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        connectionService.delete(id);
    }
}
