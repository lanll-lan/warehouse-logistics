package com.warehouse.service;

import com.warehouse.entity.Inventory;
import com.warehouse.entity.Outbound;
import com.warehouse.entity.StockMovement;
import com.warehouse.mapper.OutboundMapper;
import com.warehouse.mapper.StockMovementMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
public class OutboundService {

    @Autowired
    private OutboundMapper outboundMapper;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private StockMovementMapper stockMovementMapper;

    @Autowired
    private OrderService orderService;

    @Transactional
    public Outbound draft(Outbound outbound) {
        outboundMapper.insert(outbound);
        return outbound;
    }

    @Transactional
    public void pick(Long outboundId, Integer pickedQty) {
        Outbound outbound = outboundMapper.findById(outboundId);
        if (outbound == null || !"DRAFT".equals(outbound.getStatus())) {
            throw new RuntimeException("单据状态异常");
        }
        if (pickedQty == null || pickedQty <= 0) {
            throw new RuntimeException("拣货数量必须大于 0");
        }
        outboundMapper.pick(outboundId, pickedQty);
    }

    @Transactional
    public void confirm(Long outboundId, String trackingNo, Long confirmedBy) {
        // 1. 校验单据存在且处于已拣选状态
        Outbound outbound = outboundMapper.findById(outboundId);
        if (outbound == null || !"PICKED".equals(outbound.getStatus())) {
            throw new RuntimeException("单据状态异常");
        }
        Integer pickedQty = outbound.getPickedQty();
        if (pickedQty == null || pickedQty <= 0) {
            throw new RuntimeException("拣货数量异常");
        }

        // 2. 读取库存、校验充足，并记录变动前数量
        Inventory inv = inventoryService.getById(outbound.getInventoryId());
        if (inv == null) {
            throw new RuntimeException("库存记录不存在");
        }
        if (inv.getQuantity() < pickedQty) {
            throw new RuntimeException("库存不足");
        }
        // 幂等：同一出库单已有流水说明已过账
        if (stockMovementMapper.findByOutboundId(outboundId) != null) {
            throw new RuntimeException("该出库单已过账，请勿重复确认");
        }
        int beforeQty = inv.getQuantity();
        int afterQty = beforeQty - pickedQty;

        // 3. 运单号：优先复用"生成运单号"按钮已存到单据上的号码（WLS-11），
        //    没有才现场生成；始终不采信前端 confirm 传来的值。
        String generatedTrackingNo = (outbound.getTrackingNo() != null && !outbound.getTrackingNo().isEmpty())
                ? outbound.getTrackingNo()
                : generateTrackingNo();

        // 4. 扣库存（WLS-01 乐观锁：版本不一致会更新 0 行并抛并发冲突）
        inventoryService.adjust(outbound.getInventoryId(), -pickedQty, confirmedBy);

        // 5. 写库存流水，来源指向本次出库单
        StockMovement movement = new StockMovement();
        movement.setInventoryId(outbound.getInventoryId());
        movement.setOutboundId(outboundId);
        movement.setMovementType("OUT");
        movement.setDeltaQty(-pickedQty);
        movement.setBeforeQty(beforeQty);
        movement.setAfterQty(afterQty);
        movement.setOperatorId(confirmedBy);
        if (stockMovementMapper.insert(movement) != 1) {
            throw new RuntimeException("库存流水写入失败");
        }

        // 6. 出库单置为已确认，影响 0 行说明已被并发处理
        if (outboundMapper.confirm(outboundId, confirmedBy, generatedTrackingNo) != 1) {
            throw new RuntimeException("出库单状态更新失败，可能已被处理");
        }

        // 7. 订单置为已发货，影响 0 行说明订单状态异常
        if (orderService.ship(outbound.getOrderId()) != 1) {
            throw new RuntimeException("订单发货失败，订单状态可能异常");
        }
    }

    @Transactional
    public void withdraw(Long outboundId) {
        Outbound outbound = outboundMapper.findById(outboundId);
        if (outbound == null) {
            throw new RuntimeException("单据不存在");
        }
        if ("CONFIRMED".equals(outbound.getStatus())) {
            throw new RuntimeException("已确认的出库单不能撤回");
        }
        if (!"PICKED".equals(outbound.getStatus())) {
            throw new RuntimeException("单据状态异常");
        }
        if (outboundMapper.withdraw(outboundId) != 1) {
            throw new RuntimeException("撤回失败，单据状态可能已变更");
        }
    }

    /**
     * WLS-11：供前端"生成运单号"按钮调用。
     * 校验单据存在且未确认，生成号码并存入出库单，返回给前端展示；
     * 确认出库时 confirm() 会复用这个号码，保证前后端一致。
     */
    public String generateTrackingNoForOutbound(Long outboundId) {
        Outbound outbound = outboundMapper.findById(outboundId);
        if (outbound == null) {
            throw new RuntimeException("出库单不存在");
        }
        if ("CONFIRMED".equals(outbound.getStatus())) {
            throw new RuntimeException("已确认的出库单不能生成运单号");
        }
        String trackingNo = generateTrackingNo();
        if (outboundMapper.updateTrackingNo(outboundId, trackingNo) != 1) {
            throw new RuntimeException("运单号保存失败");
        }
        return trackingNo;
    }

    private String generateTrackingNo() {
        String stamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS").format(LocalDateTime.now());
        int salt = ThreadLocalRandom.current().nextInt(100, 1000);
        return "SF" + stamp + salt;
    }

    public List<Outbound> list(String outboundNo, String status) {
        List<Outbound> all = outboundMapper.findAll();
        if (outboundNo != null && !outboundNo.isEmpty() && status != null && !status.isEmpty()) {
            return all.stream()
                    .filter(o -> o.getOutboundNo().contains(outboundNo) && o.getStatus().equals(status))
                    .collect(Collectors.toList());
        } else if (outboundNo != null && !outboundNo.isEmpty()) {
            return all.stream()
                    .filter(o -> o.getOutboundNo().contains(outboundNo))
                    .collect(Collectors.toList());
        } else if (status != null && !status.isEmpty()) {
            return all.stream()
                    .filter(o -> o.getStatus().equals(status))
                    .collect(Collectors.toList());
        }
        return all;
    }

    public Outbound getById(Long id) {
        return outboundMapper.findById(id);
    }
}