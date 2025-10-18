package com.spozebra.zebrarfidsledsample

import androidx.lifecycle.*
import com.spozebra.zebrarfidsledsample.database.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModel(
    private val anagraficaDao: AnagraficaArticoliDao,
    private val operazioniDao: OperazioniCensimentoDao,
    private val tagsDao: TagRegistratiDao
) : ViewModel() {

    val searchQuery = MutableStateFlow("")

    val searchResults = searchQuery.flatMapLatest { query ->
        if (query.isBlank()) {
            anagraficaDao.getAllArticoli()
        } else {
            anagraficaDao.searchArticoli(query)
        }
    }.asLiveData()
    
    fun saveInventoryOperation(
        articoloId: Int,
        quantita: Int,
        tagsLetti: List<String>,
        ubicazione: String?
    ) {
        viewModelScope.launch {
            val operazione = OperazioniCensimento(
                articoloId = articoloId,
                quantitaContata = quantita,
                dataOra = java.util.Date(),
                ubicazione = ubicazione
            )
            val operazioneId = operazioniDao.insert(operazione)

            val tagsDaInserire = tagsLetti.map { tag ->
                TagRegistrati(
                    idTag = tag,
                    idOperazione = operazioneId.toInt()
                )
            }
            tagsDao.insertAll(tagsDaInserire)
        }
    }
    
    fun updateArticleDetails(articolo: AnagraficaArticoli) {
        viewModelScope.launch {
            anagraficaDao.update(articolo)
        }
    }
}

class InventoryViewModelFactory(
    private val anagraficaDao: AnagraficaArticoliDao,
    private val operazioniDao: OperazioniCensimentoDao,
    private val tagsDao: TagRegistratiDao
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InventoryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InventoryViewModel(anagraficaDao, operazioniDao, tagsDao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}