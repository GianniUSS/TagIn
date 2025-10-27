package com.spozebra.zebrarfidsledsample

import androidx.lifecycle.*
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoli
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoliDao
import com.spozebra.zebrarfidsledsample.database.UnitaDiCarico
import com.spozebra.zebrarfidsledsample.database.UnitaDiCaricoDao
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class ArticleDetailsViewModel(
    private val anagraficaArticoliDao: AnagraficaArticoliDao,
    private val unitaDiCaricoDao: UnitaDiCaricoDao,
    private val articleId: Int
) : ViewModel() {

    private val _article = MutableLiveData<AnagraficaArticoli?>()
    val article: LiveData<AnagraficaArticoli?> = _article

    private val _loadingUnits = MutableLiveData<List<UnitaDiCarico>>()
    val loadingUnits: LiveData<List<UnitaDiCarico>> = _loadingUnits

    init {
        loadArticleAndUnits()
    }

    private fun loadArticleAndUnits() {
        viewModelScope.launch {
            _article.value = anagraficaArticoliDao.getArticoloById(articleId)
            unitaDiCaricoDao.getUnitaDiCaricoPerArticolo(articleId).collect {
                _loadingUnits.value = it
            }
        }
    }

    fun updateArticle(codiceArticolo: String, descrizione: String, barcode: String, altezza: Float?, larghezza: Float?, lunghezza: Float?, peso: Float?) {
        viewModelScope.launch {
            val currentArticle = _article.value ?: return@launch
            val updatedArticle = currentArticle.copy(
                codiceArticolo = codiceArticolo,
                descrizione = descrizione,
                barcodePrincipale = barcode,
                altezza = altezza,
                larghezza = larghezza,
                lunghezza = lunghezza,
                peso = peso
            )
            anagraficaArticoliDao.update(updatedArticle)
            _article.value = updatedArticle
        }
    }
    
    fun addLoadingUnit(unit: UnitaDiCarico) {
        viewModelScope.launch {
            unitaDiCaricoDao.insert(unit)
        }
    }
}


class ArticleDetailsViewModelFactory(
    private val anagraficaArticoliDao: AnagraficaArticoliDao,
    private val unitaDiCaricoDao: UnitaDiCaricoDao,
    private val articleId: Int
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ArticleDetailsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ArticleDetailsViewModel(anagraficaArticoliDao, unitaDiCaricoDao, articleId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}