package com.warehouse.service;

import com.warehouse.entity.Inventory;
import com.warehouse.entity.StockCount;
import com.warehouse.entity.StockMovement;
import com.warehouse.mapper.InventoryMapper;
import com.warehouse.mapper.StockCountMapper;
import com.warehouse.mapper.StockMovementMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StockCountService {

    @Autowired
    private StockCountMapper stockCountMapper;

    @Autowired
    private InventoryMapper inventoryMapper;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private StockMovementMapper stockMovementMapper;

    public List<StockCount> list(Long inventoryId) {
        return stockCountMapper.findAll(inventoryId);
    }

    @Transactional
    public StockCount create(String countNo, Long inventoryId, Integer actualQty, String reason, Long countedBy) {
        if (countNo == null || countNo.trim().isEmpty()) {
            throw new RuntimeException("盘点编号不能为空");
        }
        if (inventoryId == null) {
            throw new RuntimeException("库存行不能为空");
        }
        if (actualQty == null || actualQty < 0) {
            throw new RuntimeException("实盘数量不能小于零");
        }
        if (countedBy == null) {
            throw new RuntimeException("盘点人不能为空");
        }

        Inventory inventory = inventoryMapper.findById(inventoryId);
        if (inventory == null) {
            throw new RuntimeException("库存记录不存在");
        }

        StockCount count = new StockCount();
        count.setCountNo(countNo.trim());
        count.setInventoryId(inventoryId);
        count.setSystemQty(inventory.getQuantity());
        count.setActualQty(actualQty);
        count.setStockVersion(inventory.getVersion());
        count.setReason(reason == null ? "" : reason.trim());
        count.setCountedBy(countedBy);
        try {
            stockCountMapper.insert(count);
        } catch (DuplicateKeyException e) {
            throw new RuntimeException("盘点编号已存在");
        }
        return stockCountMapper.findById(count.getId());
    }

    @Transactional
    public void submit(Long countId) {
        StockCount count = stockCountMapper.findById(countId);
        if (count == null) {
            throw new RuntimeException("盘点单不存在");
        }

        StockMovement applied = stockMovementMapper.findByCountId(countId);
        if (applied != null) {
            throw new RuntimeException("该盘点已提交，请勿重复提交");
        }

        Inventory inventory = inventoryMapper.findById(count.getInventoryId());
        if (inventory == null) {
            throw new RuntimeException("库存记录不存在");
        }
        if (!inventory.getVersion().equals(count.getStockVersion())) {
            throw new RuntimeException("数据已变化，请刷新后重新盘点");
        }

        int delta = count.getActualQty() - inventory.getQuantity();
        if (delta == 0) {
            return;
        }

        inventoryService.setQuantity(inventory.getId(), count.getActualQty(), inventory.getVersion());

        StockMovement movement = new StockMovement();
        movement.setInventoryId(inventory.getId());
        movement.setCountId(count.getId());
        movement.setMovementType("COUNT");
        movement.setDeltaQty(delta);
        movement.setBeforeQty(inventory.getQuantity());
        movement.setAfterQty(count.getActualQty());
        movement.setOperatorId(count.getCountedBy());
        stockMovementMapper.insert(movement);
    }
}
