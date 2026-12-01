package com.ysdoing.notioncal.core.notion

import com.ysdoing.notioncal.core.notion.dto.BlockListDto
import com.ysdoing.notioncal.core.notion.dto.CreatePageDto
import com.ysdoing.notioncal.core.notion.dto.DataSourceDto
import com.ysdoing.notioncal.core.notion.dto.DatabaseDto
import com.ysdoing.notioncal.core.notion.dto.PageDto
import com.ysdoing.notioncal.core.notion.dto.QueryRequestDto
import com.ysdoing.notioncal.core.notion.dto.QueryResponseDto
import com.ysdoing.notioncal.core.notion.dto.SearchRequestDto
import com.ysdoing.notioncal.core.notion.dto.SearchResponseDto
import com.ysdoing.notioncal.core.notion.dto.UpdatePageDto
import com.ysdoing.notioncal.core.notion.dto.UserDto
import com.ysdoing.notioncal.core.notion.dto.UserListDto
import com.ysdoing.notioncal.core.notion.dto.ViewDto
import com.ysdoing.notioncal.core.notion.dto.ViewListDto
import com.ysdoing.notioncal.core.notion.dto.ViewQueryDto
import com.ysdoing.notioncal.core.notion.dto.ViewQueryRequestDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** PRD §8.2 엔드포인트. */
interface NotionApi {
    @GET("v1/users/me")
    suspend fun me(): UserDto

    /** PR 3단계 '노션의 나' 후보. 통합에 '사용자 정보 읽기' 권한이 없으면 403이다. */
    @GET("v1/users")
    suspend fun users(@Query("start_cursor") startCursor: String?, @Query("page_size") pageSize: Int = 100): UserListDto

    @GET("v1/databases/{id}")
    suspend fun database(@Path("id") databaseId: String): DatabaseDto

    @GET("v1/data_sources/{id}")
    suspend fun dataSource(@Path("id") dataSourceId: String): DataSourceDto

    /** LD-01 페이지의 자식 블록(자식 DB 찾기). */
    @GET("v1/blocks/{id}/children")
    suspend fun blockChildren(
        @Path("id") blockId: String,
        @retrofit2.http.Query("start_cursor") startCursor: String?,
        @retrofit2.http.Query("page_size") pageSize: Int = 100,
    ): BlockListDto

    @GET("v1/pages/{id}")
    suspend fun page(@Path("id") pageId: String): PageDto

    @POST("v1/pages")
    suspend fun createPage(@Body body: CreatePageDto): PageDto

    @PATCH("v1/pages/{id}")
    suspend fun updatePage(@Path("id") pageId: String, @Body body: UpdatePageDto): PageDto

    @GET("v1/views")
    suspend fun views(
        @Query("data_source_id") dataSourceId: String,
        @Query("page_size") pageSize: Int = 100,
        @Query("start_cursor") startCursor: String? = null,
    ): ViewListDto

    @GET("v1/views/{id}")
    suspend fun view(@Path("id") viewId: String): ViewDto

    @POST("v1/views/{id}/queries")
    suspend fun createViewQuery(@Path("id") viewId: String, @Body body: ViewQueryRequestDto): ViewQueryDto

    @GET("v1/views/{viewId}/queries/{queryId}")
    suspend fun viewQueryPage(
        @Path("viewId") viewId: String,
        @Path("queryId") queryId: String,
        @Query("start_cursor") startCursor: String?,
        @Query("page_size") pageSize: Int = 100,
    ): ViewQueryDto

    @POST("v1/data_sources/{id}/query")
    suspend fun query(@Path("id") dataSourceId: String, @Body body: QueryRequestDto): QueryResponseDto

    /** NS-02 DB 추가: 이 연결에 공유된 data source 목록(링크 대신 골라서 등록). */
    @POST("v1/search")
    suspend fun search(@Body body: SearchRequestDto): SearchResponseDto
}
