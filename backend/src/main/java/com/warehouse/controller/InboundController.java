package com.warehouse.controller;

import com.warehouse.common.Result;
import com.warehouse.entity.Inbound;
import com.warehouse.entity.InboundLine;
import com.warehouse.service.InboundService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/inbound")
public class InboundController {

    @Autowired
    private InboundService inboundService;

    @GetMapping
    public Result<List<Inbound>> list(@RequestParam(required = false) String status) {
        return Result.success(inboundService.list(status));
    }

    @PostMapping("/draft")
    public Result<Inbound> draft(@RequestBody Map<String, String> params) {
        return Result.success(inboundService.draft(
                params.get("inboundNo"),
                params.get("sourceName"),
                parseLong(params.get("createdBy"))));
    }

    @GetMapping("/{id}/line")
    public Result<List<InboundLine>> listLines(@PathVariable Long id) {
        return Result.success(inboundService.listLines(id));
    }

    @PostMapping("/{id}/line")
    public Result<InboundLine> addLine(@PathVariable Long id, @RequestBody Map<String, String> params) {
        return Result.success(inboundService.addLine(
                id,
                parseLong(params.get("productId")),
                parseLong(params.get("locationId")),
                parseInt(params.get("quantity"))));
    }

    @DeleteMapping("/{id}/line/{lineId}")
    public Result<Void> deleteLine(@PathVariable Long id, @PathVariable Long lineId) {
        inboundService.deleteLine(id, lineId);
        return Result.success();
    }

    @PostMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Long id, HttpServletRequest request) {
        Long confirmedBy = (Long) request.getAttribute("userId");
        inboundService.confirm(id, confirmedBy);
        return Result.success();
    }

    private static Long parseLong(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        return Long.valueOf(text.trim());
    }

    private static Integer parseInt(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        return Integer.valueOf(text.trim());
    }
}
