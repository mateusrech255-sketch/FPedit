package br.com.fpagency.fpedit.data.assets

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface CloudAssetsApi {

    @GET("v1/assets/catalog")
    suspend fun getCatalog(
        @Query("type") type: String = "all",
        @Header("If-None-Match") ifNoneMatch: String? = null
    ): Response<CloudAssetsCatalogResponse>

    @GET("v1/assets/download/{id}")
    suspend fun downloadBundle(
        @Path("id") assetId: String
    ): Response<ResponseBody>

    @GET("v1/assets/file/{id}")
    suspend fun downloadExtraFile(
        @Path("id") assetId: String
    ): Response<ResponseBody>
}
