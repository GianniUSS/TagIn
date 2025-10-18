package com.spozebra.zebrarfidsledsample

import androidx.lifecycle.*
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoli
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoliDao
import com.spozebra.zebrarfidsledsample.database.UnitaDiCarico
import com.spozebra.zebrarfidsledsample.database.UnitaDiCaricoDao
import kotlinx.coroutines.launch

class ArticleDetailsViewModel(
    private val anagraficaDao: AnagraficaArticoliDao,
    private val unitaDiCaricoDao: UnitaDiCaricoDao
) : ViewModel() {

    private val _articleDetails = MutableLiveData<AnagraficaArticoli?>()
    val articleDetails: LiveData<AnagraficaArticoli?> = _articleDetails

    private val _loadingUnits = MutableLiveData<List<UnitaDiCarico>>()
    val loadingUnits: LiveData<List<UnitaDiCarico>> = _loadingUnits

    fun loadArticleData(articleId: Int) {
        viewModelScope.launch {
            _articleDetails.value = anagraficaDao.getArticoloById(articleId)
            _loadingUnits.value = unitaDiCaricoDao.getUnitaDiCaricoPerArticoloSync(articleId)
        }
    }
    
    fun updateArticle(article: AnagraficaArticoli) {
        viewModelScope.launch {
            anagraficaDao.update(article)
        }
    }
    
    fun addLoadingUnit(unitaDiCarico: UnitaDiCarico) {
        viewModelScope.launch {
            unitaDiCaricoDao.insert(unitaDiCarico)
            // Ricarica la lista per aggiornare l'UI
            _loadingUnits.value = unitaDiCaricoDao.getUnitaDiCaricoPerArticoloSync(unitaDiCarico.articoloId)
        }
    }
}

class ArticleDetailsViewModelFactory(
    private val anagraficaDao: AnagraficaArticoliDao,
    private val unitaDiCaricoDao: UnitaDiCaricoDao
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ArticleDetailsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ArticleDetailsViewModel(anagraficaDao, unitaDiCaricoDao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}