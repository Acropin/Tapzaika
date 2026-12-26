package com.acropin.owner.data.remote
import com.acropin.owner.data.model.dishImage

import com.acropin.owner.data.model.MenuItem
import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

@JsonClass(generateAdapter = true)
internal data class CashPinConfirmation(val updated: Boolean, val businessSlug: String)

@JsonClass(generateAdapter = true)
internal data class PhotoJob(val id:String,val dish:String,val status:String,val paise:Int,val paidAt:Long? = null)
@JsonClass(generateAdapter = true)
internal data class PhotoDish(val id:String,val name:String,val image:String)
@JsonClass(generateAdapter = true)
internal data class PhotoCheckout(val paid:Boolean,val checkoutUrl:String? = null)
@JsonClass(generateAdapter = true)
internal data class PhotoBoard(val paid:Boolean,val requests:List<String>,val jobs:List<PhotoJob>,val dishes:List<PhotoDish>,val seconds:Int,val totalPaise:Long) {
    val pending get() = jobs.count { it.status != "Completed" && it.status != "Failed" }
    fun estimate(count:Int) = (count + pending) * seconds
}

internal interface OwnerCatalogApi {
    @GET("api/owner/photos/{slug}")
    suspend fun photos(@Header("Authorization") token:String,@Path("slug") slug:String):Response<PhotoBoard>

    @POST("api/owner/photos/{slug}/requests")
    suspend fun requestDish(@Header("Authorization") token:String,@Path("slug") slug:String,
                            @Body fields:Map<String,String>):Response<Unit>

    @POST("api/owner/photos/{slug}/{action}")
    suspend fun photoPayment(@Header("Authorization") token:String,@Path("slug") slug:String,
                             @Path("action") action:String,@Body fields:Map<String,String>):Response<PhotoCheckout>

    @POST("api/owner/photos/{slug}/assign")
    suspend fun assignPhoto(@Header("Authorization") token:String,@Path("slug") slug:String,
                            @Body fields:Map<String,String>):Response<Unit>

    @POST("api/owner/photos/{slug}/jobs/{job}")
    suspend fun uploadPhoto(@Header("Authorization") token:String,@Path("slug") slug:String,
                            @Path("job") job:String,@retrofit2.http.Query("dish") dish:String,
                            @Body photo:okhttp3.RequestBody):Response<Unit>

    @GET("api/businesses/{slug}/orders?view=home")
    suspend fun homeOrders(@Header("Authorization") token: String, @Path("slug") slug: String,
                           @retrofit2.http.Query("offsetMinutes") offset: Int): Response<OriginOrderPage>

    @PUT("api/businesses/{slug}/staff-pin")
    suspend fun setCashPin(@Header("Authorization") token: String, @Path("slug") slug: String,
                           @Body pin: Map<String, String>): Response<CashPinConfirmation>

    @PUT("api/businesses/{slug}/tables/{id}/active")
    suspend fun setTableActive(@Header("Authorization") token: String, @Path("slug") slug: String,
                               @Path("id") id: String, @Body fields: Map<String, Boolean>): Response<OwnerTableResponse>

    @GET("api/businesses/{slug}/tables")
    suspend fun tables(@Header("Authorization") token: String, @Path("slug") slug: String): Response<OwnerTables>

    @POST("api/businesses/{slug}/tables")
    suspend fun addTable(@Header("Authorization") token: String, @Path("slug") slug: String,
                         @Body table: TableCreation): Response<OwnerTableResponse>

    @POST("api/businesses/{slug}/tables/{id}/rotate-token")
    suspend fun rotate(@Header("Authorization") token: String, @Path("slug") slug: String,
                       @Path("id") id: String): Response<OwnerTableResponse>

    @POST("api/orders/{id}/collect-cash")
    suspend fun collectCash(@Header("Authorization") token: String, @Path("id") id: String,
                            @Body pin: Map<String, String>): Response<OriginOrderResponse>

    @GET("api/businesses/{slug}/menu")
    suspend fun getMenu(@Header("Authorization") token: String, @Path("slug") slug: String): Response<OwnerCatalog>

    @PUT("api/businesses/{slug}/menu")
    suspend fun replaceMenu(@Header("Authorization") token: String, @Path("slug") slug: String,
                            @Body replacement: MenuReplacement): Response<OwnerCatalog>

    @POST("api/businesses/{slug}/menu")
    suspend fun addDish(
        @Header("Authorization") token: String, @Path("slug") slug: String, @Body dish: OwnerCatalogDishUpdate
    ): Response<OwnerCatalogDishResponse>

    @PUT("api/businesses/{slug}/menu/{id}")
    suspend fun updateDish(
        @Header("Authorization") token: String, @Path("slug") slug: String, @Path("id") id: String,
        @Body dish: OwnerCatalogDishUpdate
    ): Response<OwnerCatalogDishResponse>

    @PUT("api/businesses/{slug}/menu/{id}")
    suspend fun fillPhoto(
        @Header("Authorization") token: String, @Path("slug") slug: String, @Path("id") id: String,
        @Body fields: Map<String, String>
    ): Response<OwnerCatalogDishResponse>

    @DELETE("api/businesses/{slug}/menu/{id}")
    suspend fun deleteDish(
        @Header("Authorization") token: String, @Path("slug") slug: String, @Path("id") id: String
    ): Response<Unit>
}

@JsonClass(generateAdapter = true)
internal data class OwnerCatalog(
    val businessSlug: String,
    val categories: List<OwnerCatalogCategory>,
    val products: List<OwnerCatalogDish>
)

@JsonClass(generateAdapter = true)
internal data class OwnerCatalogCategory(val id: String, val name: String)

@JsonClass(generateAdapter = true)
internal data class OwnerCatalogDish(
    val id: String, val name: String, val categoryId: String, val price: Double,
    val description: String = "", val image: String = "", val isVeg: Boolean = true,
    val available: Boolean = true, val prepTimeMinutes: Int = 15
) {
    fun toMenuItem(categories: List<OwnerCatalogCategory>) = MenuItem(
        id = id, name = name, description = description, price = price,
        category = categories.firstOrNull { it.id == categoryId }?.name ?: categoryId,
        isAvailable = available, imageUrl = image.dishImage(), isVeg = isVeg, prepTimeMinutes = prepTimeMinutes
    )
}

@JsonClass(generateAdapter = true)
internal data class OwnerCatalogDishResponse(val product: OwnerCatalogDish)

@JsonClass(generateAdapter = true)
internal data class OwnerCatalogDishUpdate(
    val name: String, val categoryId: String, val price: Double, val description: String,
    val image: String, val isVeg: Boolean, val available: Boolean, val prepTimeMinutes: Int
)

@JsonClass(generateAdapter = true)
internal data class MenuReplacement(val expectedIds: List<String>, val products: List<OwnerCatalogDishUpdate>)
