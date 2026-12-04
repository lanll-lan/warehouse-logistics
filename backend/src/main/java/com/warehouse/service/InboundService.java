package com.warehouse.service;

import com.warehouse.entity.Inbound;
import com.warehouse.entity.InboundLine;
import com.warehouse.entity.Inventory;
import com.warehouse.entity.Location;
import com.warehouse.entity.Product;
import com.warehouse.entity.StockMovement;
import com.warehouse.mapper.InboundLineMapper;
import com.warehouse.mapper.InboundMapper;
import com.warehouse.mapper.InventoryMapper;
import com.warehouse.mapper.LocationMapper;
import com.warehouse.mapper.ProductMapper;
import com.warehouse.mapper.StockMovementMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class InboundService {

    @Autowired
    private InboundMapper inboundMapper;

    @Autowired
    private InboundLineMapper inboundLineMapper;

    @Autowired
    private InventoryMapper inventoryMapper;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private StockMovementMapper stockMovementMapper;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private LocationMapper locationMapper;

    public List<Inbound> list(String status) {
        return inboundMapper.findAll(status == null || status.trim().isEmpty() ? null : status.trim());
    }

    /** 查询入库单明细列表（供入库页面展示，WLS-13 前端需要） */
    public List<InboundLine> listLines(Long inboundId) {
        return inboundLineMapper.findByInboundId(inboundId);
    }

    @Transactional
    public Inbound draft(String inboundNo, String sourceName, Long createdBy) {
        if (inboundNo == null || inboundNo.trim().isEmpty()) {
            throw new RuntimeException("入库单号不能为空");
        }
        if (sourceName == null || sourceName.trim().isEmpty()) {
            throw new RuntimeException("入库来源不能为空");
        }
        if (createdBy == null) {
            throw new RuntimeException("登记人不能为空");
        }
        Inbound inbound = new Inbound();
        inbound.setInboundNo(inboundNo.trim());
        inbound.setSourceName(sourceName.trim());
        inbound.setCreatedBy(createdBy);
        try {
            inboundMapper.insert(inbound);
        } catch (DuplicateKeyException e) {
            throw new RuntimeException("入库单号已存在");
        }
        return inboundMapper.findById(inbound.getId());
    }

    @Transactional
    public InboundLine addLine(Long inboundId, Long productId, Long locationId, Integer quantity) {
        requireDraft(inboundId);
        if (quantity == null || quantity <= 0) {
            throw new RuntimeException("入库数量必须大于零");
        }
        requireEnabledProduct(productId);
        requireEnabledLocation(locationId);

        for (InboundLine exist : inboundLineMapper.findByInboundId(inboundId)) {
            if (exist.getProductId().equals(productId) && exist.getLocationId().equals(locationId)) {
                throw new RuntimeException("同一入库单同一货品同一库位只能有一条明细");
            }
        }

        InboundLine line = new InboundLine();
        line.setInboundId(inboundId);
        line.setProductId(productId);
        line.setLocationId(locationId);
        line.setQuantity(quantity);
        try {
            inboundLineMapper.insert(line);
        } catch (DuplicateKeyException e) {
            throw new RuntimeException("同一入库单同一货品同一库位只能有一条明细");
        }
        return line;
    }

    @Transactional
    public void deleteLine(Long inboundId, Long lineId) {
        requireDraft(inboundId);
        boolean belongs = false;
        for (InboundLine line : inboundLineMapper.findByInboundId(inboundId)) {
            if (line.getId().equals(lineId)) {
                belongs = true;
                break;
            }
        }
        if (!belongs) {
            throw new RuntimeException("明细不存在或不属于这张入库单");
        }
        inboundLineMapper.deleteById(lineId);
    }

    @Transactional
    public void confirm(Long inboundId, Long confirmedBy) {
        Inbound inbound = inboundMapper.findById(inboundId);
        if (inbound == null) {
            throw new RuntimeException("入库单不存在");
        }
        if (!"DRAFT".equals(inbound.getStatus())) {
            throw new RuntimeException("入库单已确认，不能重复确认");
        }
        if (confirmedBy == null) {
            throw new RuntimeException("确认人不能为空");
        }

        List<InboundLine> lines = inboundLineMapper.findByInboundId(inboundId);
        if (lines.isEmpty()) {
            throw new RuntimeException("入库单没有明细，不能确认");
        }
        for (InboundLine line : lines) {
            requireEnabledProduct(line.getProductId());
            requireEnabledLocation(line.getLocationId());
        }

        for (InboundLine line : lines) {
            Inventory before = inventoryMapper.findByProductAndLocation(line.getProductId(), line.getLocationId());
            int beforeQty = before == null ? 0 : before.getQuantity();

            inventoryService.adjustByProductLocation(line.getProductId(), line.getLocationId(),
                    line.getQuantity(), confirmedBy);

            Inventory after = inventoryMapper.findByProductAndLocation(line.getProductId(), line.getLocationId());

            StockMovement movement = new StockMovement();
            movement.setInventoryId(after.getId());
            movement.setInboundLineId(line.getId());
            movement.setMovementType("IN");
            movement.setDeltaQty(line.getQuantity());
            movement.setBeforeQty(beforeQty);
            movement.setAfterQty(beforeQty + line.getQuantity());
            movement.setOperatorId(confirmedBy);
            stockMovementMapper.insert(movement);
        }

        int updated = inboundMapper.confirm(inboundId, confirmedBy);
        if (updated == 0) {
            throw new RuntimeException("入库单已确认，不能重复确认");
        }
    }

    private Inbound requireDraft(Long inboundId) {
        Inbound inbound = inboundMapper.findById(inboundId);
        if (inbound == null) {
            throw new RuntimeException("入库单不存在");
        }
        if (!"DRAFT".equals(inbound.getStatus())) {
            throw new RuntimeException("入库单已确认，不能再修改明细");
        }
        return inbound;
    }

    private void requireEnabledProduct(Long productId) {
        if (productId == null) {
            throw new RuntimeException("货品不能为空");
        }
        Product product = productMapper.findById(productId);
        if (product == null) {
            throw new RuntimeException("货品不存在");
        }
        if (!Boolean.TRUE.equals(product.getEnabled())) {
            throw new RuntimeException("货品已停用，不能用于入库");
        }
    }

    private void requireEnabledLocation(Long locationId) {
        if (locationId == null) {
            throw new RuntimeException("库位不能为空");
        }
        Location location = locationMapper.findById(locationId);
        if (location == null) {
            throw new RuntimeException("库位不存在");
        }
        if (!Boolean.TRUE.equals(location.getEnabled())) {
            throw new RuntimeException("库位已停用，不能用于入库");
        }
    }
}
