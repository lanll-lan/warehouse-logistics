package com.warehouse.mapper;

import com.warehouse.entity.Inbound;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface InboundMapper {

    @Select("SELECT * FROM inbound WHERE id = #{id}")
    Inbound findById(Long id);

    @Select("SELECT * FROM inbound WHERE (#{status,jdbcType=VARCHAR} IS NULL OR status = #{status,jdbcType=VARCHAR}) ORDER BY created_at DESC, id DESC")
    List<Inbound> findAll(String status);

    @Insert("INSERT INTO inbound (inbound_no, source_name, status, created_by, created_at) " +
            "VALUES (#{inboundNo}, #{sourceName}, 'DRAFT', #{createdBy}, NOW())")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Inbound inbound);

    @Update("UPDATE inbound SET status = 'CONFIRMED', confirmed_by = #{confirmedBy}, confirmed_at = NOW() " +
            "WHERE id = #{id} AND status = 'DRAFT'")
    int confirm(Long id, Long confirmedBy);
}
