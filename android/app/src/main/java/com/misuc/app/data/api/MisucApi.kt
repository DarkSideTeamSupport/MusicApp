package com.misuc.app.data.api

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface MisucApi {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestDto): TokenPairDto

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequestDto): UserDto

    @GET("me")
    suspend fun me(): UserDto

    @GET("tracks")
    suspend fun tracks(
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 50,
    ): CursorPageDto<TrackDto>

    @GET("artists")
    suspend fun artists(
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 50,
    ): CursorPageDto<ArtistDto>

    @GET("artists/{id}")
    suspend fun artist(@Path("id") id: String): ArtistDto

    @GET("albums")
    suspend fun albums(
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 50,
    ): CursorPageDto<AlbumDto>

    @GET("albums/{id}")
    suspend fun album(@Path("id") id: String): AlbumDto

    @GET("genres")
    suspend fun genres(): List<GenreDto>

    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("type") type: String = "all",
        @Query("limit") limit: Int = 20,
        @Query("genre") genre: String? = null,
    ): SearchDto

    @GET("recommendations")
    suspend fun recommendations(@Query("limit") limit: Int = 20): List<TrackDto>

    @GET("wave")
    suspend fun wave(
        @Query("limit") limit: Int = 30,
        @Query("occupation") occupation: String? = null,
        @Query("character") character: String? = null,
        @Query("mood") mood: String? = null,
        @Query("language") language: String? = null,
    ): List<TrackDto>

    @GET("wave/track/{id}")
    suspend fun waveByTrack(
        @Path("id") id: String,
        @Query("limit") limit: Int = 30,
    ): List<TrackDto>

    @GET("me/likes")
    suspend fun likes(
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 50,
    ): CursorPageDto<TrackDto>

    @POST("tracks/{id}/like")
    suspend fun like(@Path("id") id: String): LikeDto

    @DELETE("tracks/{id}/like")
    suspend fun unlike(@Path("id") id: String): LikeDto

    @GET("playlists")
    suspend fun playlists(
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 50,
    ): CursorPageDto<PlaylistDto>

    @GET("playlists/{id}")
    suspend fun playlist(@Path("id") id: String): PlaylistDetailDto

    @POST("playlists/{id}/tracks")
    suspend fun addTrackToPlaylist(
        @Path("id") id: String,
        @Body body: PlaylistTrackAddDto,
    ): PlaylistDto

    @POST("playlists")
    suspend fun createPlaylist(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: PlaylistCreateDto,
    ): PlaylistDto

    @GET("tracks/{id}")
    suspend fun track(@Path("id") id: String): TrackDto

    @POST("import/playlist")
    suspend fun importPlaylist(@Body body: ImportPlaylistRequestDto): ImportPlaylistStartDto

    @GET("import/playlist/{jobId}")
    suspend fun importPlaylistStatus(@Path("jobId") jobId: String): ImportPlaylistStatusDto

    @POST("uploads/track/init")
    suspend fun initTrackUpload(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: TrackUploadInitDto,
    ): UploadInitDto

    @POST("uploads/track/complete")
    suspend fun completeTrackUpload(@Body body: TrackUploadCompleteDto): UploadCompleteDto

    @GET("app/android")
    suspend fun androidUpdate(): AppUpdateDto

    @GET("search/external")
    suspend fun externalSearch(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10,
    ): ExternalSearchDto

    @POST("search/external/download")
    suspend fun externalDownload(@Body body: ExternalDownloadRequestDto): ExternalDownloadDto
}
