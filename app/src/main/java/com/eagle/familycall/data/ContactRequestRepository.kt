package com.eagle.familycall.data

import com.eagle.familycall.model.ContactRequest
import com.eagle.familycall.model.FamilySearchResult
import com.eagle.familycall.model.User
import kotlinx.coroutines.flow.Flow

/**
 * Compatibility facade delegating all contact request operations to [FamilyRepository]
 * using the single canonical [com.eagle.familycall.model.ContactRequest] model.
 */
object ContactRequestRepository {

    fun getContactRequestsFlow(): Flow<List<ContactRequest>> =
        FamilyRepository.getContactRequestsFlow()

    fun getIncomingContactRequestsFlow(uid: String): Flow<List<ContactRequest>> =
        FamilyRepository.getIncomingContactRequestsFlow(uid)

    suspend fun searchFamilyByEagleId(rawEagleId: String): FamilySearchResult =
        FamilyRepository.searchFamilyByEagleId(rawEagleId)

    suspend fun sendContactRequest(targetUser: User): Result<Unit> =
        FamilyRepository.sendContactRequest(targetUser)

    suspend fun sendContactRequest(targetEagleId: String): Result<Unit> =
        FamilyRepository.sendContactRequest(targetEagleId)

    suspend fun acceptContactRequest(request: ContactRequest): Result<Unit> =
        FamilyRepository.acceptContactRequest(request)

    suspend fun rejectContactRequest(requestId: String): Result<Unit> =
        FamilyRepository.rejectContactRequest(requestId)
}
