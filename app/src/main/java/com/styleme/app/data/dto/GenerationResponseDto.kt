package com.styleme.app.data.dto

import com.google.gson.annotations.SerializedName

data class GenerationResponseDto(
    @SerializedName("output") val output: Any?,
    @SerializedName("error") val error: String?,
    @SerializedName("status") val status: String?
)

data class ImageOutputDto(
    @SerializedName("url") val url: String?,
    @SerializedName("blob") val blob: String?
)
