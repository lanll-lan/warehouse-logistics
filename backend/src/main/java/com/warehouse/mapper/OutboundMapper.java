package com.warehouse.mapper;

import com.warehouse.entity.Outbound;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface OutboundMapper {

    @Select("SELECT * FROM outbound WHERE outbound_no = #{outboundNo}")
    Outbound findByNo(String outboundNo);

    @Select("SELECT * FROM outbound WHERE id = #{id}")
    Outbound findById(Long id);

    @Select("SELECT * FROM outbound ORDER BY created_at DESC")
    List<Outbound> findAll();

    @Insert("INSERT INTO outbound (outbound_no, order_id, inventory_id, picked_qty, status, tracking_no, created_by, created_at) VALUES (#{outboundNo}, #{orderId}, #{inventoryId}, #{pickedQty}, 'DRAFT', #{trackingNo}, #{createdBy}, NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Outbound outbound);

    @Update("UPDATE outbound SET picked_qty = #{pickedQty}, status = 'PICKED' WHERE id = #{id} AND status = 'DRAFT'")
    int pick(Long id, Integer pickedQty);

    @Update("UPDATE outbound SET status = 'CONFIRMED', confirmed_by = #{confirmedBy}, confirmed_at = NOW(), tracking_no = #{trackingNo} WHERE id = #{id} AND status = 'PICKED'")
    int confirm(Long id, Long confirmedBy, String trackingNo);

    @Update("UPDATE outbound SET status = 'DRAFT', picked_qty = NULL WHERE id = #{id} AND status = 'PICKED'")
    int withdraw(Long id);

    // WLS-11：前端点击"生成运单号"时，把服务端生成的号码存到该出库单，
    // 确认出库时复用此号码，保证前端显示与实际入库的运单号一致。
    @Update("UPDATE outbound SET tracking_no = #{trackingNo} WHERE id = #{id}")
    int updateTrackingNo(Long id, String trackingNo);
}