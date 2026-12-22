-- 创建库
CREATE DATABASE IF NOT EXISTS `yun-picture-db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE `yun-picture-db`;

-- 用户表
create table if not exists user (
    id bigint auto_increment comment 'id' primary key,
    userAccount varchar(256) not null comment '账号',
    userPassword varchar(512) not null comment '密码',
    userName varchar(256) null comment '用户昵称',
    userAvatar varchar(1024) null comment '用户头像',
    userProfile varchar(512) null comment '用户简介',
    userRole varchar(256) default 'user' not null comment '用户角色：user/admin',
    editTime datetime default CURRENT_TIMESTAMP not null comment '编辑时间',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete tinyint default 0 not null comment '是否删除',
    vipExpireTime datetime NULL COMMENT '会员过期时间',
    vipCode varchar(128) NULL COMMENT '会员兑换码',
    vipNumber bigint NULL COMMENT '会员编号',
    UNIQUE KEY uk_userAccount (userAccount),
    INDEX idx_userName (userName)
) comment '用户' collate = utf8mb4_unicode_ci;

-- 图片表
create table if not exists picture (
    id bigint auto_increment comment 'id' primary key,
    url varchar(512) not null comment '图片 url',
    name varchar(128) not null comment '图片名称',
    introduction varchar(512) null comment '简介',
    category varchar(64) null comment '分类',
    tags varchar(512) null comment '标签（JSON 数组）',
    picSize bigint null comment '图片体积',
    picWidth int null comment '图片宽度',
    picHeight int null comment '图片高度',
    picScale double null comment '图片宽高比例',
    picFormat varchar(32) null comment '图片格式',
    userId bigint not null comment '创建用户 id',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    editTime datetime default CURRENT_TIMESTAMP not null comment '编辑时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete tinyint default 0 not null comment '是否删除',
    reviewStatus int default 0 not null comment '审核状态：0-待审核; 1-通过; 2-拒绝',
    reviewMessage varchar(512) null comment '审核信息',
    reviewerId bigint null comment '审核人 ID',
    reviewTime datetime null comment '审核时间',
    thumbnailUrl varchar(512) null comment '缩略图 url',
    aiTags varchar(1024) null comment 'AI 标签（JSON 数组）',
    aiDescription varchar(1024) null comment 'AI 图片描述',
    aiScene varchar(255) null comment 'AI 场景识别结果',
    aiColors varchar(512) null comment 'AI 颜色识别结果（JSON 数组）',
    aiTheme varchar(255) null comment 'AI 主题识别结果',
    aiOcrText varchar(2048) null comment 'AI OCR 文本识别结果',
    spaceId bigint null comment '空间 id（为空表示公共空间）',
    folderId bigint null comment '分类目录 id（为空表示空间根目录）',
    picColor varchar(16) null comment '图片主色调',
    INDEX idx_name (name),
    INDEX idx_introduction (introduction),
    INDEX idx_category (category),
    INDEX idx_tags (tags),
    INDEX idx_userId (userId),
    INDEX idx_reviewStatus (reviewStatus),
    INDEX idx_spaceId (spaceId),
    INDEX idx_folderId (folderId),
    FULLTEXT KEY ft_search (aiOcrText, aiDescription, name) WITH PARSER ngram
) comment '图片' collate = utf8mb4_unicode_ci;

-- 空间表
create table if not exists space(
    id bigint auto_increment comment 'id' primary key,
    spaceName varchar(128) null comment '空间名称',
    spaceLevel int default 0 null comment '空间级别：0-普通版 1-专业版 2-旗舰版',
    maxSize bigint default 0 null comment '空间图片的最大总大小',
    maxCount bigint default 0 null comment '空间图片的最大数量',
    totalSize bigint default 0 null comment '当前空间下图片的总大小',
    totalCount bigint default 0 null comment '当前空间下的图片数量',
    userId bigint not null comment '创建用户 id',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    editTime datetime default CURRENT_TIMESTAMP not null comment '编辑时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete tinyint default 0 not null comment '是否删除',
    spaceType int default 0 not null comment '空间类型：0-私有 1-团队',
    inviteCode varchar(32) null comment '团队空间邀请码',
    index idx_userId (userId),
    index idx_spaceName (spaceName),
    index idx_spaceLevel (spaceLevel),
    index idx_spaceType (spaceType),
    unique key uk_inviteCode (inviteCode)
) comment '空间' collate = utf8mb4_unicode_ci;

-- 空间分类目录表（支持嵌套）
create table if not exists space_folder (
    id bigint not null comment 'id' primary key,
    spaceId bigint not null comment '所属空间 id',
    parentId bigint default 0 not null comment '父目录 id，0 表示根目录',
    name varchar(80) not null comment '目录名称',
    userId bigint not null comment '创建用户 id',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete tinyint default 0 not null comment '是否删除',
    INDEX idx_folder_spaceId (spaceId),
    INDEX idx_folder_parentId (parentId)
) comment '空间分类目录' collate = utf8mb4_unicode_ci;

-- 设计方案库表（用户保存的配图方案快照）
create table if not exists design_plan (
    id bigint not null comment 'id' primary key,
    userId bigint not null comment '保存用户 id',
    title varchar(128) not null comment '方案标题',
    query varchar(1024) not null comment '用户原始需求',
    summary varchar(4096) null comment '助手回复的文字说明',
    planSource varchar(64) null comment '方案来源',
    spaceId bigint null comment '检索范围空间 id（为空表示公共图库）',
    groupCount int default 0 not null comment '方案组数',
    pictureCount int default 0 not null comment '方案图片总数',
    groupsJson longtext null comment '方案分组快照（AssistantPlanGroup 列表 JSON）',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    isDelete tinyint default 0 not null comment '是否删除',
    INDEX idx_design_plan_userId (userId),
    INDEX idx_design_plan_createTime (createTime)
) comment '设计方案库' collate = utf8mb4_unicode_ci;

-- 空间成员表
create table if not exists space_user (
    id bigint auto_increment comment 'id' primary key,
    spaceId bigint not null comment '空间 id',
    userId bigint not null comment '用户 id',
    spaceRole varchar(128) default 'viewer' null comment '空间角色：viewer/editor/admin',
    createTime datetime default CURRENT_TIMESTAMP not null comment '创建时间',
    updateTime datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '更新时间',
    UNIQUE KEY uk_spaceId_userId (spaceId, userId),
    INDEX idx_spaceId (spaceId),
    INDEX idx_userId (userId)
) comment '空间用户关联' collate = utf8mb4_unicode_ci;
