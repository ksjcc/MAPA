package com.web.yunpicturebackend.agent.archive;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.web.yunpicturebackend.model.vo.assistant.ArchiveProposalVO;

import cn.hutool.core.util.StrUtil;

/**
 * 归档方案短期存储。
 * <p>
 * 整理分为「生成方案（只读预览）」和「用户确认后执行」两步，方案需要跨请求保留。
 * 单机内存足够；每个方案带过期时间，确认时用原子 claim 防止同一次方案被重复执行。
 */
@Component
public class ArchiveProposalStore {

  public record Entry(Long userId, ArchiveProposalVO proposal) {
  }

  private final Map<String, Entry> proposals = new ConcurrentHashMap<>();

  public void put(Long userId, ArchiveProposalVO proposal) {
    if (userId == null || proposal == null || StrUtil.isBlank(proposal.getProposalId())) {
      return;
    }
    cleanup();
    proposals.put(proposal.getProposalId(), new Entry(userId, proposal));
  }

  /**
   * 取出并移除方案。只有方案所属用户、且未过期时才算领取成功，保证确认接口幂等。
   */
  public Entry claim(String proposalId, Long userId) {
    if (StrUtil.isBlank(proposalId) || userId == null) {
      return null;
    }
    Entry entry = proposals.get(proposalId);
    if (entry == null) {
      return null;
    }
    ArchiveProposalVO proposal = entry.proposal();
    if (isExpired(proposal, System.currentTimeMillis())) {
      proposals.remove(proposalId, entry);
      return null;
    }
    if (!Objects.equals(entry.userId(), userId)) {
      return null;
    }
    if (!proposals.remove(proposalId, entry)) {
      return null;
    }
    return entry;
  }

  /**
   * 执行失败时把方案放回，用户可稍后重试。
   */
  public void restore(Entry entry) {
    if (entry == null || entry.proposal() == null || StrUtil.isBlank(entry.proposal().getProposalId())) {
      return;
    }
    proposals.putIfAbsent(entry.proposal().getProposalId(), entry);
  }

  private void cleanup() {
    long now = System.currentTimeMillis();
    proposals.entrySet().removeIf(item -> isExpired(item.getValue().proposal(), now));
  }

  private boolean isExpired(ArchiveProposalVO proposal, long now) {
    return proposal == null || proposal.getExpireAt() == null || proposal.getExpireAt() < now;
  }
}
