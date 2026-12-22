package com.web.yunpicturebackend.Service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.web.yunpicturebackend.model.dto.designplan.DesignPlanQueryRequest;
import com.web.yunpicturebackend.model.dto.designplan.DesignPlanSaveRequest;
import com.web.yunpicturebackend.model.entity.DesignPlan;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.designplan.DesignPlanVO;

/**
 * 设计方案库服务：保存 / 分页 / 查看 / 删除用户保存的配图方案。
 */
public interface DesignPlanService extends IService<DesignPlan> {

  /**
   * 保存一套配图方案，返回记录 id。
   */
  Long savePlan(DesignPlanSaveRequest request, User loginUser);

  /**
   * 分页查询当前用户的设计方案。
   */
  Page<DesignPlanVO> pageMyPlans(DesignPlanQueryRequest request, User loginUser);

  /**
   * 查看单条设计方案。
   */
  DesignPlanVO getPlan(Long id, User loginUser);

  /**
   * 删除单条设计方案。
   */
  Boolean deletePlan(Long id, User loginUser);
}
