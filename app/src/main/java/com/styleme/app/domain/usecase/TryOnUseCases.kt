package com.styleme.app.domain.usecase

import com.styleme.app.domain.model.*
import com.styleme.app.domain.repository.TryOnRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GenerateTryOnUseCase @Inject constructor(
    private val tryOnRepository: TryOnRepository
) {
    suspend operator fun invoke(request: TryOnRequest): Result<TryOnResult> {
        if (request.personPhotoUri.isBlank()) return Result.failure(IllegalArgumentException("Person photo required"))
        if (request.clothPhotoUri.isBlank()) return Result.failure(IllegalArgumentException("Cloth photo required"))
        return tryOnRepository.generateTryOn(request)
    }
}

class SaveResultUseCase @Inject constructor(
    private val tryOnRepository: TryOnRepository
) {
    suspend operator fun invoke(result: TryOnResult) = tryOnRepository.saveResult(result)
}

class GetSavedResultsUseCase @Inject constructor(
    private val tryOnRepository: TryOnRepository
) {
    operator fun invoke(): Flow<List<TryOnResult>> = tryOnRepository.getSavedResults()
}

class DeleteResultUseCase @Inject constructor(
    private val tryOnRepository: TryOnRepository
) {
    suspend operator fun invoke(id: String) = tryOnRepository.deleteResult(id)
}

class SaveApiTokenUseCase @Inject constructor(
    private val tryOnRepository: TryOnRepository
) {
    suspend operator fun invoke(token: String) = tryOnRepository.saveApiToken(token)
}

class GetApiTokenUseCase @Inject constructor(
    private val tryOnRepository: TryOnRepository
) {
    suspend operator fun invoke(): String = tryOnRepository.getApiToken()
}

class GetDesignsUseCase {
    operator fun invoke(gender: Gender): List<ClothDesign> {
        return when (gender) {
            Gender.MALE -> listOf(
                ClothDesign("kurta", "Kurta", Gender.MALE, "tune", "Classic long kurta with straight cut", "overall"),
                ClothDesign("kameez", "Kameez", Gender.MALE, "checkroom", "Traditional kameez with collar", "upper"),
                ClothDesign("tshirt", "T-Shirt", Gender.MALE, "checkroom", "Casual round-neck t-shirt", "upper"),
                ClothDesign("shalwar_kameez", "Shalwar Kameez", Gender.MALE, "auto_awesome", "Complete shalwar kameez set", "overall"),
                ClothDesign("waistcoat", "Waistcoat", Gender.MALE, "checkroom", "Formal waistcoat over kurta", "outer"),
                ClothDesign("sherwani", "Sherwani", Gender.MALE, "auto_awesome", "Royal sherwani for special occasions", "overall"),
                ClothDesign("polo", "Polo Shirt", Gender.MALE, "checkroom", "Smart casual polo shirt", "upper"),
                ClothDesign("panjabi", "Panjabi", Gender.MALE, "auto_awesome", "Elegant panjabi design", "upper"),
                ClothDesign("trousers", "Trousers", Gender.MALE, "auto_awesome", "Formal or casual trousers", "lower"),
                ClothDesign("shalwar", "Shalwar", Gender.MALE, "auto_awesome", "Loose-fit shalwar pants", "lower")
            )
            Gender.FEMALE -> listOf(
                ClothDesign("kurti", "Kurti", Gender.FEMALE, "checkroom", "Stylish short kurti", "upper"),
                ClothDesign("saree", "Saree", Gender.FEMALE, "auto_awesome", "Elegant saree drape", "overall"),
                ClothDesign("lehenga", "Lehenga", Gender.FEMALE, "auto_awesome", "Festive lehenga choli", "overall"),
                ClothDesign("salwar_kameez", "Salwar Kameez", Gender.FEMALE, "auto_awesome", "Classic salwar kameez", "overall"),
                ClothDesign("anarkali", "Anarkali", Gender.FEMALE, "auto_awesome", "Flowing anarkali suit", "overall"),
                ClothDesign("gown", "Gown", Gender.FEMALE, "auto_awesome", "Western-style evening gown", "overall"),
                ClothDesign("shirt", "Shirt", Gender.FEMALE, "checkroom", "Casual button-up shirt", "upper"),
                ClothDesign("frock", "Frock", Gender.FEMALE, "auto_awesome", "Pretty frock design", "overall"),
                ClothDesign("palazzo", "Palazzo Pants", Gender.FEMALE, "auto_awesome", "Wide-leg palazzo pants", "lower"),
                ClothDesign("shorts", "Shorts", Gender.FEMALE, "auto_awesome", "Casual summer shorts", "lower")
            )
        }
    }
}
