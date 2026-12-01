package com.warehouse.mapper;

import com.warehouse.entity.StockCount;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface StockCountMapper {

    @Select("SELECT * FROM stock_count WHERE id = #{id}")
    StockCount findById(Long id);

    @Select("SELECT * FROM stock_count WHERE (#{inventoryId,jdbcType=BIGINT} IS NULL OR inventory_id = #{inventoryId,jdbcType=BIGINT}) " +
            "ORDER BY counted_at DESC, id DESC")
    List<StockCount> findAll(Long inventoryId);

    @Insert("INSERT INTO stock_count (count_no, inventory_id, system_qty, actual_qty, stock_version, reason, counted_by, counted_at) " +
            "VALUES (#{countNo}, #{inventoryId}, #{systemQty}, #{actualQty}, #{stockVersion}, #{reason}, #{countedBy}, NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(StockCount stockCount);
}
