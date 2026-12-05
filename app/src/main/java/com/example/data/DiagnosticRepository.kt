package com.example.data

import kotlinx.coroutines.flow.Flow

class DiagnosticRepository(private val dao: DiagnosticSnapshotDao) {
    val snapshots: Flow<List<DiagnosticSnapshotEntity>> = dao.getAllSnapshots()

    suspend fun saveSnapshot(snapshot: DiagnosticSnapshotEntity) {
        dao.insertSnapshot(snapshot)
    }

    suspend fun deleteSnapshot(id: Long) {
        dao.deleteSnapshotById(id)
    }

    suspend fun clearAllSnapshots() {
        dao.clearAll()
    }
}
