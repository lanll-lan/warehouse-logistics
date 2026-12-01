package com.warehouse.mapper;

import com.warehouse.entity.InboundLine;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface InboundLineMapper {

    @Select("SELECT * FROM inbound_line WHERE inbound_id = #{inboundId} ORDER BY id")
    List<InboundLine> findByInboundId(Long inboundId);

    @Insert("INSERT INTO inbound_line (inbound_id, product_id, location_id, quantity) " +
            "VALUES (#{inboundId}, #{productId}, #{locationId}, #{quantity})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(InboundLine line);

    @Delete("DELETE FROM inbound_line WHERE id = #{id}")
    int deleteById(Long id);
}
