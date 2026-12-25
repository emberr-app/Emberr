// Turns the properties of imported notes into property blocks, creating custom properties and tags the space doesn't have.
package com.emberr.domain.importer.notes

import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.domain.importer.ImportedProperty
import com.emberr.domain.importer.PropertyDestination
import com.emberr.domain.importer.newImportId
import com.emberr.domain.importer.withImportedValue
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.repository.PropertyRepository

/** Saves the properties of one import into one space. */
internal class ImportedPropertySaver(
    private val propertyRepository: PropertyRepository,
    private val spaceId: String,
    private val createdItems: ItemsCreatedByImport,
    private val now: Long
) {

    private val customPropertiesByName = mutableMapOf<String, CustomPropertyEntity>()

    /** Returns a filled block for each property, leaving out those whose value can't be read. */
    suspend fun propertyBlocksFor(properties: List<ImportedProperty>): List<NoteBlock> {
        val propertyBlocks = mutableListOf<NoteBlock>()
        for (property in properties) {
            val filledBlock = emptyBlockFor(property.destination).withImportedValue(property.value) ?: continue
            if (filledBlock.valueType.holdsTags) createTagsOf(filledBlock)
            propertyBlocks += filledBlock
        }
        return propertyBlocks
    }

    /** Returns a block without a value for the built-in or custom property. */
    private suspend fun emptyBlockFor(destination: PropertyDestination): PropertyBlock =
        when (destination) {
            is PropertyDestination.BuiltIn -> PropertyBlock(id = newImportId(), propertyType = destination.propertyType, updatedAt = now)
            is PropertyDestination.Custom -> {
                val customProperty = customPropertyFor(destination)
                PropertyBlock(
                    id = newImportId(),
                    customPropertyId = customProperty.propertyId,
                    customLabel = customProperty.name,
                    customValueType = customProperty.valueType,
                    updatedAt = now
                )
            }
        }

    /** Finds the space's property with this name, or creates it. */
    private suspend fun customPropertyFor(destination: PropertyDestination.Custom): CustomPropertyEntity {
        val key = destination.name.lowercase()
        val knownProperty = customPropertiesByName[key] ?: propertyRepository.findCustomPropertyInSpace(spaceId, destination.name)
        val customProperty = knownProperty ?: createCustomProperty(destination)
        customPropertiesByName[key] = customProperty
        return customProperty
    }

    /** Creates the property and records it, so stopping the import can remove it. */
    private suspend fun createCustomProperty(destination: PropertyDestination.Custom): CustomPropertyEntity {
        val createdProperty = finishEvenIfStopped {
            propertyRepository.createCustomPropertyInSpace(spaceId, destination.name, destination.valueType)
        }
        createdItems.customPropertyIds += createdProperty.propertyId
        return createdProperty
    }

    /** Creates the block's tags that the space doesn't have. */
    private suspend fun createTagsOf(propertyBlock: PropertyBlock) {
        val createdTags = finishEvenIfStopped {
            propertyRepository.createPropertyTagsInSpace(spaceId, propertyBlock.tagPoolKey, propertyBlock.tags)
        }
        createdItems.propertyTagIds += createdTags.map { it.tagId }
    }
}
