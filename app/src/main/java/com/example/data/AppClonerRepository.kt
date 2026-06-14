package com.example.data

import kotlinx.coroutines.flow.Flow

class AppClonerRepository(private val dao: AppClonerDao) {

    val allClones: Flow<List<ClonedAppInstance>> = dao.getAllClones()

    suspend fun getCloneById(id: Int): ClonedAppInstance? {
        return dao.getCloneById(id)
    }

    fun getCloneByIdFlow(id: Int): Flow<ClonedAppInstance?> {
        return dao.getCloneByIdFlow(id)
    }

    suspend fun insertClone(clone: ClonedAppInstance): Long {
        return dao.insertClone(clone)
    }

    suspend fun updateClone(clone: ClonedAppInstance) {
        dao.updateClone(clone)
    }

    suspend fun deleteClone(clone: ClonedAppInstance) {
        dao.deleteClone(clone)
    }

    fun getCredentialsForClone(cloneId: Int): Flow<List<SavedCredential>> {
        return dao.getCredentialsForClone(cloneId)
    }

    suspend fun insertCredential(credential: SavedCredential): Long {
        return dao.insertCredential(credential)
    }

    suspend fun updateCredential(credential: SavedCredential) {
        dao.updateCredential(credential)
    }

    suspend fun deleteCredential(credential: SavedCredential) {
        dao.deleteCredential(credential)
    }
}
