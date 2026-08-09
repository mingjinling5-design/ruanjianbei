package com.it.g.aifix.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.it.g.aifix.entity.AgentToolConfirmation;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

public interface AgentToolConfirmationMapper extends BaseMapper<AgentToolConfirmation> {

    @Update("UPDATE agent_tool_confirmations "
            + "SET status = #{claimedStatus}, confirmed_by = #{confirmedBy}, confirmed_at = #{confirmedAt}, updated_at = #{updatedAt} "
            + "WHERE confirmation_id = #{confirmationId} AND status = 'WAITING_CONFIRMATION' AND deleted = 0")
    int claimForExecution(
            @Param("confirmationId") String confirmationId,
            @Param("claimedStatus") String claimedStatus,
            @Param("confirmedBy") Long confirmedBy,
            @Param("confirmedAt") LocalDateTime confirmedAt,
            @Param("updatedAt") LocalDateTime updatedAt
    );

    @Update("UPDATE agent_tool_confirmations "
            + "SET status = #{expiredStatus}, error_message = #{errorMessage}, updated_at = #{updatedAt} "
            + "WHERE confirmation_id = #{confirmationId} AND status = 'WAITING_CONFIRMATION' AND deleted = 0")
    int expireIfWaiting(
            @Param("confirmationId") String confirmationId,
            @Param("expiredStatus") String expiredStatus,
            @Param("errorMessage") String errorMessage,
            @Param("updatedAt") LocalDateTime updatedAt
    );
}
