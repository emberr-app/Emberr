package com.emberr.domain.repository

import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.data.local.room.entity.PropertyTagEntity
import com.emberr.domain.model.PropertyValueType
import kotlinx.coroutines.flow.Flow

interface PropertyRepository {
    fun getPropertyTags(propertyKey: String): Flow<List<PropertyTagEntity>>
    fun getAllPropertyTags(): Flow<List<PropertyTagEntity>>
    suspend fun createPropertyTag(propertyKey: String, name: String)
    suspend fun createPropertyTagsInSpace(spaceId: String, propertyKey: String, names: List<String>): List<PropertyTagEntity>
    suspend fun reorderPropertyTags(propertyKey: String, orderedNames: List<String>)
    suspend fun setPropertyTagColor(propertyKey: String, name: String, colorName: String?)
    suspend fun renamePropertyTag(propertyKey: String, oldName: String, newName: String)
    suspend fun deletePropertyTag(propertyKey: String, name: String)
    suspend fun getPropertyTagsModifiedSince(timestamp: Long): List<PropertyTagEntity>
    suspend fun applyRemotePropertyTag(tag: PropertyTagEntity)
    fun getCustomProperties(): Flow<List<CustomPropertyEntity>>
    suspend fun createCustomProperty(name: String, valueType: PropertyValueType): CustomPropertyEntity
    suspend fun findCustomPropertyInSpace(spaceId: String, name: String): CustomPropertyEntity?
    suspend fun createCustomPropertyInSpace(spaceId: String, name: String, valueType: PropertyValueType): CustomPropertyEntity
    suspend fun renameCustomProperty(propertyId: String, newName: String)
    suspend fun deleteCustomProperty(propertyId: String)
    suspend fun deleteCustomPropertiesAndTags(propertyIds: List<String>, tagIds: List<String>)
    suspend fun getCustomPropertiesModifiedSince(timestamp: Long): List<CustomPropertyEntity>
    suspend fun applyRemoteCustomProperty(property: CustomPropertyEntity)
    suspend fun deleteSavedTagsOf(propertyKey: String)
}
