package com.warehouse.controller;

import com.warehouse.common.Result;
import com.warehouse.entity.StockCount;
import com.warehouse.service.StockCountService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stock-count")
public class StockCountController {

    @Autowired
    private StockCountService stockCountService;

    @GetMapping
    public Result<List<StockCount>> list(@RequestParam(required = false) Long inventoryId) {
        return Result.success(stockCountService.list(inventoryId));
    }

    @PostMapping
    public Result<StockCount> create(@RequestBody Map<String, String> params) {
        return Result.success(stockCountService.create(
                params.get("countNo"),
                parseLong(params.get("inventoryId")),
                parseInt(params.get("actualQty")),
                params.get("reason"),
                parseLong(params.get("countedBy"))));
    }

    @PostMapping("/{id}/submit")
    public Result<Void> submit(@PathVariable Long id) {
        stockCountService.submit(id);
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
