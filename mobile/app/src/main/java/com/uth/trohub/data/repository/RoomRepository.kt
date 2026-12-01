package com.uth.trohub.data.repository

import com.uth.trohub.data.local.dao.RoomDao
import com.uth.trohub.data.local.entity.RoomEntity
import com.uth.trohub.data.local.entity.toEntity
import com.uth.trohub.data.model.RoomRequest
import com.uth.trohub.data.model.RoomResponse
import com.uth.trohub.data.model.RoomStatusRequest
import com.uth.trohub.data.network.RoomApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomRepository(
    private val roomDao: RoomDao,
    private val roomApiService: RoomApiService
) {
    fun getRoomsFlow(propertyId: String): Flow<List<RoomResponse>> {
        return roomDao.getRoomsByPropertyFlow(propertyId).map { entities ->
            entities.map { it.toResponse() }
        }
    }

    suspend fun getCachedRooms(propertyId: String): List<RoomResponse> {
        return roomDao.getRoomsByProperty(propertyId).map { it.toResponse() }
    }

    suspend fun refreshRooms(propertyId: String): Result<List<RoomResponse>> {
        return try {
            val response = roomApiService.list(propertyId)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val remoteRooms = response.body()?.result ?: emptyList()
                roomDao.upsertRooms(remoteRooms.map { it.toEntity() })
                Result.success(remoteRooms)
            } else {
                Result.failure(Exception(response.body()?.message ?: "Không thể tải danh sách phòng"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createRoom(propertyId: String, request: RoomRequest): Result<RoomResponse> {
        return try {
            val response = roomApiService.create(propertyId, request)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val newRoom = response.body()?.result!!
                roomDao.upsertRoom(newRoom.toEntity())
                Result.success(newRoom)
            } else {
                val msg = response.body()?.message ?: response.getErrorMessage("Lỗi tạo phòng")
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.toUserFriendlyMessage("Lỗi tạo phòng")))
        }
    }

    suspend fun updateRoom(propertyId: String, roomId: String, request: RoomRequest): Result<RoomResponse> {
        return try {
            val response = roomApiService.update(propertyId, roomId, request)
            if (response.isSuccessful && response.body()?.code == 1000) {
                val updated = response.body()?.result!!
                roomDao.upsertRoom(updated.toEntity())
                Result.success(updated)
            } else {
                val msg = response.body()?.message ?: response.getErrorMessage("Lỗi cập nhật phòng")
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.toUserFriendlyMessage("Lỗi cập nhật phòng")))
        }
    }

    suspend fun changeStatus(propertyId: String, roomId: String, status: String): Result<RoomResponse> {
        return try {
            val response = roomApiService.changeStatus(propertyId, roomId, RoomStatusRequest(status))
            if (response.isSuccessful && response.body()?.code == 1000) {
                val updated = response.body()?.result!!
                roomDao.upsertRoom(updated.toEntity())
                Result.success(updated)
            } else {
                val msg = response.body()?.message ?: response.getErrorMessage("Lỗi đổi trạng thái")
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.toUserFriendlyMessage("Lỗi đổi trạng thái")))
        }
    }

    suspend fun deleteRoom(propertyId: String, roomId: String): Result<Unit> {
        return try {
            val response = roomApiService.delete(propertyId, roomId)
            if (response.isSuccessful) {
                roomDao.deleteRoomById(roomId)
                Result.success(Unit)
            } else {
                val msg = response.getErrorMessage("Lỗi xóa phòng")
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.toUserFriendlyMessage("Lỗi xóa phòng")))
        }
    }
}
