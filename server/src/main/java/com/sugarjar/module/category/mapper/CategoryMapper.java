package com.sugarjar.module.category.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sugarjar.module.category.entity.Category;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CategoryMapper extends BaseMapper<Category> {

    /** 这个分类下（未删除的）账目数。删除分类前检查：有账目只能隐藏。 */
    @Select("SELECT COUNT(*) FROM bk_transaction WHERE category_id = #{categoryId} AND deleted = 0")
    long countTransactions(@Param("categoryId") Long categoryId);
}
