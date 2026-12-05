package com.sugarjar.module.category.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sugarjar.module.category.entity.Category;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface CategoryMapper extends BaseMapper<Category> {

    /** 这个分类下（未删除的）账目数。删除分类前检查：有账目只能隐藏。 */
    @Select("SELECT COUNT(*) FROM bk_transaction WHERE category_id = #{categoryId} AND deleted = 0")
    long countTransactions(@Param("categoryId") Long categoryId);

    /** 批量插入分类并回填自增 id（新建账本复制系统分类时用，减少往返次数）。 */
    @Insert("<script>"
            + "INSERT INTO bk_category (ledger_id, parent_id, type, code, name_zh, name_en, icon, color, sort_order, hidden) VALUES "
            + "<foreach collection='list' item='c' separator=','>"
            + "(#{c.ledgerId}, #{c.parentId}, #{c.type}, #{c.code}, #{c.nameZh}, #{c.nameEn}, #{c.icon}, #{c.color}, #{c.sortOrder}, #{c.hidden})"
            + "</foreach>"
            + "</script>")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertBatch(List<Category> list);
}
