package com.web.yunpicturebackend.Service;

import java.util.List;

import javax.servlet.http.HttpServletRequest;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.web.yunpicturebackend.model.dto.space.SpaceAddRequest;
import com.web.yunpicturebackend.model.dto.space.SpaceQueryRequest;
import com.web.yunpicturebackend.model.dto.space.analyze.SpaceRankAnalyzeRequest;
import com.web.yunpicturebackend.model.dto.space.analyze.SpaceUserAnalyzeRequest;
import com.web.yunpicturebackend.model.entity.Space;
import com.web.yunpicturebackend.model.entity.User;
import com.web.yunpicturebackend.model.vo.SpaceVO;
import com.web.yunpicturebackend.model.vo.space.analyze.SpaceUserAnalyzeResponse;

public interface SpaceService extends IService<Space> {
    /**
     * 创建空间
     *
     * @param spaceAddRequest
     * @param loginUser
     * @return
     */
    long addSpace(SpaceAddRequest spaceAddREQUEST, User loginUser);

    /**
     * 校验空间
     *
     * @param space
     * @param add   是否为创建时检验
     */
    void validSpace(Space sapce, boolean add);

    /**
     * 获取空间包装类（单条）
     *
     * @param space
     * @param request
     * @return
     */
    SpaceVO getSpaceVO(Space space, HttpServletRequest request);

    /**
     * 获取空间包装类（分页）
     *
     * @param spacePage
     * @param request
     * @return
     */
    Page<SpaceVO> getSpaceVOPage(Page<Space> spacePage, HttpServletRequest request);

    /**
     * 获取查询对象
     *
     * @param spaceQueryRequest
     * @return
     */
    QueryWrapper<Space> getQueryWrapper(SpaceQueryRequest spaceQueryRequest);

    /**
     * 根据空间级别填充空间对象
     *
     * @param space
     */
    void fillSpaceBySpaceLevel(Space space);

    /**
     * 校验空间权限
     *
     * @param loginUser
     * @param space
     */
    void checkSpaceAuth(User loginUser, Space space);

    /**
     * 获取团队空间邀请码，不存在时自动生成
     *
     * @param spaceId 空间 id
     * @return 邀请码
     */
    String getOrCreateInviteCode(Long spaceId);

    /**
     * 重置团队空间邀请码（旧邀请码立即失效）
     *
     * @param spaceId 空间 id
     * @return 新的邀请码
     */
    String resetInviteCode(Long spaceId);
}
