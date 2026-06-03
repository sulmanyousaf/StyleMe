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
                ClothDesign("kurta", "Kurta", Gender.MALE, "tune", "Classic long kurta with straight cut"),
                ClothDesign("kameez", "Kameez", Gender.MALE, "shirt", "Traditional kameez with collar"),
                ClothDesign("tshirt", "T-Shirt", Gender.MALE, "checkroom", "Casual round-neck t-shirt"),
                ClothDesign("shawal_kameez", "Shalwar Kameez", Gender.MALE, "dry_cleaning", "Complete shalwar kameez set"),
                ClothDesign("waistcoat", "Waistcoat", Gender.MALE, "vest", "Formal waistcoat over kurta"),
                ClothDesign("sherwani", "Sherwani", Gender.MALE, "card_travel", "Royal sherwani for special occasions"),
                ClothDesign("polo", "Polo Shirt", Gender.MALE, "sports_tennis", "Smart casual polo shirt"),
                ClothDesign("panjabi", "Panjabi", Gender.MALE, "auto_awesome", "Elegant panjabi design")
            )
            Gender.FEMALE -> listOf(
                ClothDesign("kurti", "Kurti", Gender.FEMALE, "checkroom", "Stylish short kurti"),
                ClothDesign("saree", "Saree", Gender.FEMALE, "dry_cleaning", "Elegant saree drape"),
                ClothDesign("lehenga", "Lehenga", Gender.FEMALE, "celebration", "Festive lehenga choli"),
                ClothDesign("salwar_kameez", "Salwar Kameez", Gender.FEMALE, "auto_awesome", "Classic salwar kameez"),
                ClothDesign("anarkali", "Anarkali", Gender.FEMALE, "card_travel", "Flowing anarkali suit"),
                ClothDesign("gown", "Gown", Gender.FEMALE, "diamond", "Western-style evening gown"),
                ClothDesign("shirt", "Shirt", Gender.FEMALE, "shirt", "Casual button-up shirt"),
                ClothDesign("frocks", "Frock", Gender.FEMALE, "star", "Pretty frock design")
            )
        }
    }
}
