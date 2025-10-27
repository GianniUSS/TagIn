package com.spozebra.zebrarfidsledsample

import androidx.lifecycle.*
import com.spozebra.zebrarfidsledsample.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

class InventoryViewModel(
    private val anagraficaArticoliDao: AnagraficaArticoliDao,
    private val operazioniCensimentoDao: OperazioniCensimentoDao,
    private val tagRegistratiDao: TagRegistratiDao
) : ViewModel() {

    val searchQuery = MutableLiveData<String>("")

    val searchResults: LiveData<List<AnagraficaArticoli>> = searchQuery.switchMap { query ->
        liveData(Dispatchers.IO) {
            if (query.isNullOrEmpty() || query.length < 2) {
                emit(emptyList())
            } else {
                emit(anagraficaArticoliDao.searchArticoli("%$query%"))
            }
        }
    }

    fun saveInventoryOperation(articoloId: Int, quantity: Int, tags: List<String>, location: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val operazione = OperazioniCensimento(
                articoloId = articoloId,
                quantitaContata = quantity,
                dataOra = Date(),
                ubicazione = location
            )
            val operazioneId = operazioniCensimentoDao.insert(operazione)

            if (tags.isNotEmpty()) {
                val tagsToInsert = tags.map { tag ->
                    TagRegistrati(idTag = tag, idOperazione = operazioneId.toInt())
                }
                tagRegistratiDao.insertAll(tagsToInsert)
            }
        }
    }
}

class InventoryViewModelFactory(
    private val anagraficaArticoliDao: AnagraficaArticoliDao,
    private val operazioniCensimentoDao: OperazioniCensimentoDao,
    private val tagRegistratiDao: TagRegistratiDao
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InventoryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InventoryViewModel(anagraficaArticoliDao, operazioniCensimentoDao, tagRegistratiDao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}