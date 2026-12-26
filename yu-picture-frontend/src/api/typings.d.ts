declare namespace API {
  type BaseResponseBoolean_ = {
    code?: number
    data?: boolean
    message?: string
  }

  type BaseResponseCreateOutPaintingTaskResponse_ = {
    code?: number
    data?: CreateOutPaintingTaskResponse
    message?: string
  }

  type BaseResponseGetOutPaintingTaskResponse_ = {
    code?: number
    data?: GetOutPaintingTaskResponse
    message?: string
  }

  type BaseResponseInt_ = {
    code?: number
    data?: number
    message?: string
  }

  type BaseResponseListImageSearchResult_ = {
    code?: number
    data?: ImageSearchResult[]
    message?: string
  }

  type BaseResponseListPictureVO_ = {
    code?: number
    data?: PictureVO[]
    message?: string
  }

  type BaseResponseListSpace_ = {
    code?: number
    data?: Space[]
    message?: string
  }

  type BaseResponseListSpaceCategoryAnalyzeResponse_ = {
    code?: number
    data?: SpaceCategoryAnalyzeResponse[]
    message?: string
  }

  type BaseResponseListSpaceLevel_ = {
    code?: number
    data?: SpaceLevel[]
    message?: string
  }

  type BaseResponseListSpaceSizeAnalyzeResponse_ = {
    code?: number
    data?: SpaceSizeAnalyzeResponse[]
    message?: string
  }

  type BaseResponseListSpaceTagAnalyzeResponse_ = {
    code?: number
    data?: SpaceTagAnalyzeResponse[]
    message?: string
  }

  type BaseResponseListSpaceUserAnalyzeResponse_ = {
    code?: number
    data?: SpaceUserAnalyzeResponse[]
    message?: string
  }

  type BaseResponseListSpaceUserVO_ = {
    code?: number
    data?: SpaceUserVO[]
    message?: string
  }

  type BaseResponseLoginUserVO_ = {
    code?: number
    data?: LoginUserVO
    message?: string
  }

  type BaseResponseLong_ = {
    code?: number
    data?: number | string
    message?: string
  }

  type BaseResponsePagePicture_ = {
    code?: number
    data?: PagePicture_
    message?: string
  }

  type BaseResponsePagePictureVO_ = {
    code?: number
    data?: PagePictureVO_
    message?: string
  }

  type BaseResponsePageSpace_ = {
    code?: number
    data?: PageSpace_
    message?: string
  }

  type BaseResponsePageSpaceVO_ = {
    code?: number
    data?: PageSpaceVO_
    message?: string
  }

  type BaseResponsePageUserVO_ = {
    code?: number
    data?: PageUserVO_
    message?: string
  }

  type BaseResponsePicture_ = {
    code?: number
    data?: Picture
    message?: string
  }

  type BaseResponsePictureTagCategory_ = {
    code?: number
    data?: PictureTagCategory
    message?: string
  }

  type BaseResponsePictureVO_ = {
    code?: number
    data?: PictureVO
    message?: string
  }

  type BaseResponseSpace_ = {
    code?: number
    data?: Space
    message?: string
  }

  type BaseResponseSpaceUsageAnalyzeResponse_ = {
    code?: number
    data?: SpaceUsageAnalyzeResponse
    message?: string
  }

  type BaseResponseSpaceUser_ = {
    code?: number
    data?: SpaceUser
    message?: string
  }

  type BaseResponseSpaceVO_ = {
    code?: number
    data?: SpaceVO
    message?: string
  }

  type BaseResponseString_ = {
    code?: number
    data?: string
    message?: string
  }

  type BaseResponseUser_ = {
    code?: number
    data?: User
    message?: string
  }

  type BaseResponseUserVO_ = {
    code?: number
    data?: UserVO
    message?: string
  }

  type CreateOutPaintingTaskResponse = {
    code?: string
    message?: string
    output?: Output
    requestId?: string
  }

  type CreatePictureOutPaintingTaskRequest = {
    parameters?: Parameters
    pictureId?: number | string
  }

  type DeleteRequest = {
    id?: number | string
  }

  type GetOutPaintingTaskResponse = {
    output?: Output1
    requestId?: string
  }

  type getPictureByIdUsingGETParams = {
    /** id */
    id?: number | string
  }

  type getPictureOutPaintingTaskUsingGETParams = {
    /** taskId */
    taskId?: string
  }

  type getPictureVOByIdUsingGETParams = {
    /** id */
    id?: number | string
  }

  type getSpaceByIdUsingGETParams = {
    /** id */
    id?: number | string
  }

  type getSpaceVOByIdUsingGETParams = {
    /** id */
    id?: number | string
  }

  type getUserByIdUsingGETParams = {
    /** id */
    id?: number | string
  }

  type getUserVOByIdUsingGETParams = {
    /** id */
    id?: number | string
  }

  type ImageSearchResult = {
    fromUrl?: string
    thumbUrl?: string
  }

  type LoginUserVO = {
    createTime?: string
    editTime?: string
    id?: number | string
    updateTime?: string
    userAccount?: string
    userAvatar?: string
    userName?: string
    userProfile?: string
    userRole?: string
  }

  type Output = {
    taskId?: string
    taskStatus?: string
  }

  type Output1 = {
    code?: string
    endTime?: string
    message?: string
    outputImageUrl?: string
    scheduledTime?: string
    submitTime?: string
    taskId?: string
    taskMetrics?: TaskMetrics
    taskStatus?: string
  }

  type PagePicture_ = {
    current?: number
    pages?: number
    records?: Picture[]
    size?: number
    total?: number
  }

  type PagePictureVO_ = {
    current?: number
    pages?: number
    records?: PictureVO[]
    size?: number
    total?: number
  }

  type PageSpace_ = {
    current?: number
    pages?: number
    records?: Space[]
    size?: number
    total?: number
  }

  type PageSpaceVO_ = {
    current?: number
    pages?: number
    records?: SpaceVO[]
    size?: number
    total?: number
  }

  type PageUserVO_ = {
    current?: number
    pages?: number
    records?: UserVO[]
    size?: number
    total?: number
  }

  type Parameters = {
    addWatermark?: boolean
    angle?: number
    bestQuality?: boolean
    bottomOffset?: number
    leftOffset?: number
    limitImageSize?: boolean
    outputRatio?: string
    rightOffset?: number
    topOffset?: number
    xScale?: number
    yScale?: number
  }

  type Picture = {
    category?: string
    createTime?: string
    editTime?: string
    id?: number | string
    introduction?: string
    isDelete?: number
    name?: string
    picColor?: string
    picFormat?: string
    picHeight?: number
    picScale?: number
    picSize?: number
    picWidth?: number
    reviewMessage?: string
    reviewStatus?: number
    reviewTime?: string
    reviewerId?: number | string
    spaceId?: number | string
    tags?: string
    thumbnailUrl?: string
    updateTime?: string
    url?: string
    userId?: number | string
  }

  type PictureEditByBatchRequest = {
    category?: string
    nameRule?: string
    pictureIdList?: (number | string)[]
    spaceId?: number | string
    tags?: string[]
  }

  type PictureEditRequest = {
    category?: string
    id?: number | string
    introduction?: string
    name?: string
    tags?: string[]
  }

  type PictureQueryRequest = {
    category?: string
    current?: number
    endEditTime?: string
    folderId?: number | string
    folderIds?: (number | string)[]
    id?: number | string
    introduction?: string
    name?: string
    nullFolderId?: boolean
    nullSpaceId?: boolean
    pageSize?: number
    picFormat?: string
    picHeight?: number
    picScale?: number
    picSize?: number
    picWidth?: number
    reviewMessage?: string
    reviewStatus?: number
    reviewTime?: string
    reviewerId?: number | string
    searchText?: string
    sortField?: string
    sortOrder?: string
    spaceId?: number | string
    startEditTime?: string
    tags?: string[]
    userId?: number | string
  }

  type PictureReviewRequest = {
    id?: number | string
    reviewMessage?: string
    reviewStatus?: number
  }

  type PictureTagCategory = {
    categoryList?: string[]
    tagList?: string[]
  }

  type PictureUpdateRequest = {
    category?: string
    id?: number | string
    introduction?: string
    name?: string
    tags?: string[]
  }

  type PictureUploadByBatchRequest = {
    count?: number
    namePrefix?: string
    searchText?: string
  }

  type PictureUploadRequest = {
    fileUrl?: string
    folderId?: number | string
    id?: number | string
    picName?: string
    spaceId?: number | string
  }

  type PictureVO = {
    category?: string
    createTime?: string
    editTime?: string
    folderId?: number | string
    id?: number | string
    introduction?: string
    name?: string
    permissionList?: string[]
    picColor?: string
    picFormat?: string
    picHeight?: number
    picScale?: number
    picSize?: number
    picWidth?: number
    spaceId?: number | string
    tags?: string[]
    thumbnailUrl?: string
    updateTime?: string
    url?: string
    user?: UserVO
    userId?: number | string
    /** AI OCR 识别的图内文字 */
    aiOcrText?: string
    /** AI 分析的一句话描述（为空表示尚未完成分析） */
    aiDescription?: string
    /** AI 标签（JSON 数组字符串） */
    aiTags?: string
    /** AI 识别场景 */
    aiScene?: string
    /** AI 识别主题 */
    aiTheme?: string
    /** AI 识别颜色（JSON 数组字符串） */
    aiColors?: string
    /** 配图方案匹配理由（仅方案/助手检索结果填充） */
    matchReason?: string
  }

  type SearchPictureByColorRequest = {
    picColor?: string
    spaceId?: number | string
  }

  type SearchPictureByPictureRequest = {
    pictureId?: number | string
  }

  type Space = {
    createTime?: string
    editTime?: string
    id?: number | string
    isDelete?: number
    maxCount?: number
    maxSize?: number
    spaceLevel?: number
    spaceName?: string
    spaceType?: number
    totalCount?: number
    totalSize?: number
    updateTime?: string
    userId?: number | string
  }

  type SpaceAddRequest = {
    spaceLevel?: number
    spaceName?: string
    spaceType?: number
  }

  type SpaceCategoryAnalyzeRequest = {
    queryAll?: boolean
    queryPublic?: boolean
    spaceId?: number | string
  }

  type SpaceCategoryAnalyzeResponse = {
    category?: string
    count?: number
    totalSize?: number
  }

  type SpaceEditRequest = {
    id?: number | string
    spaceName?: string
  }

  type SpaceFolderVO = {
    createTime?: string
    id?: number | string
    name?: string
    parentId?: number | string
    pictureCount?: number
    spaceId?: number | string
    updateTime?: string
    userId?: number | string
  }

  type FolderAddRequest = {
    name?: string
    parentId?: number | string
    spaceId?: number | string
  }

  type FolderUpdateRequest = {
    id?: number | string
    name?: string
  }

  type FolderMovePictureRequest = {
    folderId?: number | string
    pictureId?: number | string
  }

  type SpaceLevel = {
    maxCount?: number
    maxSize?: number
    text?: string
    value?: number
  }

  type SpaceQueryRequest = {
    current?: number
    id?: number | string
    pageSize?: number
    sortField?: string
    sortOrder?: string
    spaceLevel?: number
    spaceName?: string
    spaceType?: number
    userId?: number | string
  }

  type SpaceRankAnalyzeRequest = {
    topN?: number
    queryAll?: boolean
    queryPublic?: boolean
    spaceId?: number | string
  }

  type SpaceSizeAnalyzeRequest = {
    queryAll?: boolean
    queryPublic?: boolean
    spaceId?: number | string
  }

  type SpaceSizeAnalyzeResponse = {
    count?: number
    sizeRange?: string
  }

  type SpaceTagAnalyzeRequest = {
    queryAll?: boolean
    queryPublic?: boolean
    spaceId?: number | string
  }

  type SpaceTagAnalyzeResponse = {
    count?: number
    tag?: string
  }

  type SpaceUpdateRequest = {
    id?: number | string
    maxCount?: number
    maxSize?: number
    spaceLevel?: number
    spaceName?: string
  }

  type SpaceUsageAnalyzeRequest = {
    queryAll?: boolean
    queryPublic?: boolean
    spaceId?: number | string
  }

  type SpaceUsageAnalyzeResponse = {
    countUsageRatio?: number
    maxCount?: number
    maxSize?: number
    sizeUsageRatio?: number
    usedCount?: number
    usedSize?: number
  }

  type SpaceUser = {
    createTime?: string
    id?: number | string
    spaceId?: number | string
    spaceRole?: string
    updateTime?: string
    userId?: number | string
  }

  type SpaceUserAddRequest = {
    spaceId?: number | string
    spaceRole?: string
    userId?: number | string
  }

  type SpaceInviteCodeRequest = {
    spaceId?: number | string
  }

  type SpaceJoinRequest = {
    inviteCode?: string
  }

  type SpaceUserAnalyzeRequest = {
    queryAll?: boolean
    queryPublic?: boolean
    spaceId?: number | string
    timeDimension?: string
    userId?: number | string
  }

  type SpaceUserAnalyzeResponse = {
    count?: number
    period?: string
  }

  type SpaceUserEditRequest = {
    id?: number | string
    spaceRole?: string
  }

  type SpaceUserQueryRequest = {
    id?: number | string
    spaceId?: number | string
    spaceRole?: string
    userId?: number | string
  }

  type SpaceUserVO = {
    createTime?: string
    id?: number | string
    space?: SpaceVO
    spaceId?: number | string
    spaceRole?: string
    updateTime?: string
    user?: UserVO
    userId?: number | string
  }

  type SpaceVO = {
    createTime?: string
    editTime?: string
    id?: number | string
    maxCount?: number
    maxSize?: number
    permissionList?: string[]
    spaceLevel?: number
    spaceName?: string
    spaceType?: number
    totalCount?: number
    totalSize?: number
    updateTime?: string
    user?: UserVO
    userId?: number | string
  }

  type TaskMetrics = {
    failed?: number
    succeeded?: number
    total?: number
  }

  type testDownloadFileUsingGETParams = {
    /** filepath */
    filepath?: string
  }

  type uploadPictureUsingPOSTParams = {
    fileUrl?: string
    folderId?: number | string
    id?: number | string
    picName?: string
    spaceId?: number | string
  }

  type User = {
    createTime?: string
    editTime?: string
    id?: number | string
    isDelete?: number
    updateTime?: string
    userAccount?: string
    userAvatar?: string
    userName?: string
    userPassword?: string
    userProfile?: string
    userRole?: string
    vipCode?: string
    vipExpireTime?: string
    vipNumber?: number
  }

  type UserAddRequest = {
    userAccount?: string
    userAvatar?: string
    userName?: string
    userProfile?: string
    userRole?: string
  }

  type UserLoginRequest = {
    userAccount?: string
    userPassword?: string
  }

  type UserQueryRequest = {
    current?: number
    id?: number | string
    pageSize?: number
    sortField?: string
    sortOrder?: string
    userAccount?: string
    userName?: string
    userProfile?: string
    userRole?: string
  }

  type UserRegisterRequest = {
    checkPassword?: string
    userAccount?: string
    userPassword?: string
  }

  type UserUpdateRequest = {
    id?: number | string
    userAvatar?: string
    userName?: string
    userProfile?: string
    userRole?: string
  }

  type UserVO = {
    createTime?: string
    id?: number | string
    userAccount?: string
    userAvatar?: string
    userName?: string
    userProfile?: string
    userRole?: string
    vipCode?: string
    vipExpireTime?: string
    vipNumber?: number
  }

  type VipExchangeRequest = {
    vipCode?: string
  }

  /* ------------------------------------------------------------------
   * AI 配图方案（/plan/parse）：统一中间表示 IR
   * 与后端 SearchIntent / QueryGroup 保持一致
   * ---------------------------------------------------------------- */
  type QueryGroup = {
    id?: number | string
    name?: string
    keywords?: string[]
    tags?: string[]
    rationale?: string
    pictureIds?: (number | string)[]
    coverage?: string
  }

  type SearchIntent = {
    rawQuery?: string
    intent?: string
    mustInclude?: string[]
    mustExclude?: string[]
    mood?: string
    semanticQuery?: string
    softKeywords?: string[]
    groups?: QueryGroup[]
    expandLevel?: string
    fallback?: boolean
    task?: 'FIND' | 'SEARCH' | 'ANALYZE' | 'ARCHIVE' | 'CHITCHAT' | string
    taskProbability?: number
    planSource?: string
  }

  type IntentParseRequest = {
    query?: string
  }

  type BaseResponseSearchIntent_ = {
    code?: number
    data?: SearchIntent
    message?: string
  }

  /* ------------------------------------------------------------------
   * 配图方案统一检索（/plan/search）
   * 智能搜索页、空间详情页语句查找与配图灵感助手共用同一套引擎
   * ---------------------------------------------------------------- */
  type PlanSearchRequest = {
    query?: string
    spaceId?: number | string
    folderIds?: (number | string)[]
    nullFolderId?: boolean
  }

  type PlanSearchResponse = {
    intent?: SearchIntent
    groups?: AssistantPlanGroup[]
  }

  type BaseResponsePlanSearchResponse_ = {
    code?: number
    data?: PlanSearchResponse
    message?: string
  }

  /* ------------------------------------------------------------------
   * AI 智能助手（/agent/chat）
   * ---------------------------------------------------------------- */
  type AgentRequest = {
    message?: string
    spaceId?: number | string
  }

  type BaseResponseString_ = {
    code?: number
    data?: string
    message?: string
  }

  /* ------------------------------------------------------------------
   * 配图灵感助手（/assistant/chat、/assistant/archive/confirm）
   * 与后端 AssistantChatResponse / ArchiveProposalVO / ArchiveResult 保持一致
   * ---------------------------------------------------------------- */
  type AssistantChatRequest = {
    query?: string
    spaceId?: number | string
  }

  type AssistantPlanGroup = {
    id?: number | string
    name?: string
    title?: string
    narrative?: string
    rationale?: string
    keywords?: string[]
    tags?: string[]
    coverage?: string
    pictures?: PictureVO[]
  }

  type ArchiveProposalItem = {
    pictureId?: number | string
    pictureName?: string
    pictureUrl?: string
    tags?: string[]
    currentCategory?: string
    targetCategory?: string
  }

  type ArchiveProposal = {
    proposalId?: string
    spaceId?: number | string
    userRequirement?: string
    categoryDimension?: string
    categories?: string[]
    totalPictures?: number
    categorySummary?: Record<string, number>
    items?: ArchiveProposalItem[]
    expireAt?: number
  }

  type AssistantChatResponse = {
    task?: string
    taskProbability?: number
    planSource?: string
    reply?: string
    intent?: SearchIntent
    groups?: AssistantPlanGroup[]
    archiveProposal?: ArchiveProposal
  }

  type BaseResponseAssistantChatResponse_ = {
    code?: number
    data?: AssistantChatResponse
    message?: string
  }

  type ArchiveConfirmRequest = {
    proposalId?: string
  }

  type ArchivePictureRecord = {
    pictureId?: number | string
    pictureName?: string
    fromCategory?: string
    toCategory?: string
  }

  type ArchiveResult = {
    spaceId?: number | string
    userRequirement?: string
    categoryDimension?: string
    categories?: string[]
    totalPictures?: number
    archivedCount?: number
    categorySummary?: Record<string, number>
    records?: ArchivePictureRecord[]
  }

  type BaseResponseArchiveResult_ = {
    code?: number
    data?: ArchiveResult
    message?: string
  }

  /* ------------------------------------------------------------------
   * 设计方案库（/design-plan/*）
   * 保存助手回复中的多组配图方案，供后续查看与复用
   * ---------------------------------------------------------------- */
  type DesignPlanSaveRequest = {
    query?: string
    title?: string
    summary?: string
    planSource?: string
    spaceId?: number | string
    groups?: AssistantPlanGroup[]
  }

  type DesignPlanQueryRequest = {
    current?: number
    pageSize?: number
    searchText?: string
  }

  type DesignPlanVO = {
    id?: number | string
    userId?: number | string
    title?: string
    query?: string
    summary?: string
    planSource?: string
    spaceId?: number | string
    groupCount?: number
    pictureCount?: number
    groups?: AssistantPlanGroup[]
    createTime?: string
    updateTime?: string
  }

  type PageDesignPlanVO_ = {
    current?: number
    pages?: number
    records?: DesignPlanVO[]
    size?: number
    total?: number
  }

  type BaseResponseDesignPlanVO_ = {
    code?: number
    data?: DesignPlanVO
    message?: string
  }

  type BaseResponsePageDesignPlanVO_ = {
    code?: number
    data?: PageDesignPlanVO_
    message?: string
  }
}
