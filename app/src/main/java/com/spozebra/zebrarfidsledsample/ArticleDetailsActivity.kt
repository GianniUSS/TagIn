package com.spozebra.zebrarfidsledsample

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.spozebra.zebrarfidsledsample.database.AnagraficaArticoli
import com.spozebra.zebrarfidsledsample.database.AppDatabase
import com.spozebra.zebrarfidsledsample.database.UnitaDiCarico

class ArticleDetailsActivity : AppCompatActivity() {

    private val articleId by lazy { intent.getIntExtra("ARTICLE_ID", -1) }

    private val viewModel: ArticleDetailsViewModel by viewModels {
        val database = AppDatabase.getDatabase(this)
        ArticleDetailsViewModelFactory(database.anagraficaArticoliDao(), database.unitaDiCaricoDao(), articleId)
    }

    // Viste Dettagli Articolo
    private lateinit var codeEditText: TextInputEditText
    private lateinit var descriptionEditText: TextInputEditText
    private lateinit var barcodeEditText: TextInputEditText
    private lateinit var heightEditText: TextInputEditText
    private lateinit var widthEditText: TextInputEditText
    private lateinit var lengthEditText: TextInputEditText
    private lateinit var weightEditText: TextInputEditText
    private lateinit var saveButton: Button
    
    // Viste Unità di Carico (Visualizzazione)
    private lateinit var loadingUnitsContainer: LinearLayout
    private lateinit var noLoadingUnitsTextView: TextView
    
    // Viste Unità di Carico (Aggiunta)
    private lateinit var unitDescriptionEditText: TextInputEditText
    private lateinit var unitQuantityEditText: TextInputEditText
    private lateinit var unitHeightEditText: TextInputEditText
    private lateinit var unitWidthEditText: TextInputEditText
    private lateinit var unitLengthEditText: TextInputEditText
    private lateinit var unitWeightEditText: TextInputEditText
    private lateinit var addUnitButton: Button
    
    private var currentArticle: AnagraficaArticoli? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_article_details)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Dettagli Articolo"

        bindViews()
        setupListeners()
        observeViewModel()
    }

    private fun bindViews() {
        // Dettagli
        codeEditText = findViewById(R.id.details_code_edittext)
        descriptionEditText = findViewById(R.id.details_description_edittext)
        barcodeEditText = findViewById(R.id.details_barcode_edittext)
        heightEditText = findViewById(R.id.details_height_edittext)
        widthEditText = findViewById(R.id.details_width_edittext)
        lengthEditText = findViewById(R.id.details_length_edittext)
        weightEditText = findViewById(R.id.details_weight_edittext)
        saveButton = findViewById(R.id.details_save_button)
        
        // Visualizzazione Unità
        loadingUnitsContainer = findViewById(R.id.loading_units_container)
        noLoadingUnitsTextView = findViewById(R.id.no_loading_units_textview)
        
        // Aggiunta Unità
        unitDescriptionEditText = findViewById(R.id.unit_description_edittext)
        unitQuantityEditText = findViewById(R.id.unit_quantity_edittext)
        unitHeightEditText = findViewById(R.id.unit_height_edittext)
        unitWidthEditText = findViewById(R.id.unit_width_edittext)
        unitLengthEditText = findViewById(R.id.unit_length_edittext)
        unitWeightEditText = findViewById(R.id.unit_weight_edittext)
        addUnitButton = findViewById(R.id.add_unit_button)
    }

    private fun setupListeners() {
        saveButton.setOnClickListener { handleSave() }
        addUnitButton.setOnClickListener { handleAddUnit() }
    }

    private fun observeViewModel() {
        viewModel.article.observe(this) { article ->
            currentArticle = article
            article?.let { displayArticleDetails(it) }
        }
        viewModel.loadingUnits.observe(this) { units ->
            displayLoadingUnits(units)
        }
    }

    private fun displayArticleDetails(article: AnagraficaArticoli) {
        codeEditText.setText(article.codiceArticolo)
        descriptionEditText.setText(article.descrizione)
        barcodeEditText.setText(article.barcodePrincipale ?: "")
        heightEditText.setText(article.altezza?.toString() ?: "")
        widthEditText.setText(article.larghezza?.toString() ?: "")
        lengthEditText.setText(article.lunghezza?.toString() ?: "")
        weightEditText.setText(article.peso?.toString() ?: "")
    }

    private fun displayLoadingUnits(units: List<UnitaDiCarico>) {
        loadingUnitsContainer.removeAllViews()
        if (units.isEmpty()) {
            noLoadingUnitsTextView.visibility = View.VISIBLE
        } else {
            noLoadingUnitsTextView.visibility = View.GONE
            for (unit in units) {
                val unitView = TextView(this).apply {
                    text = "${unit.descrizioneUnita} (${unit.quantitaPezzi} pz): ${unit.lunghezza}x${unit.larghezza}x${unit.altezza} cm, ${unit.pesoTotale ?: "N/D"} kg"
                    textSize = 16f
                    setPadding(0, 8, 0, 8)
                }
                loadingUnitsContainer.addView(unitView)
            }
        }
    }
    
    private fun handleSave() {
        viewModel.updateArticle(
            codiceArticolo = codeEditText.text.toString(),
            descrizione = descriptionEditText.text.toString(),
            barcode = barcodeEditText.text.toString(),
            altezza = heightEditText.text.toString().toFloatOrNull(),
            larghezza = widthEditText.text.toString().toFloatOrNull(),
            lunghezza = lengthEditText.text.toString().toFloatOrNull(),
            peso = weightEditText.text.toString().toFloatOrNull()
        )
        hideKeyboardAndClearFocus(saveButton)
        Toast.makeText(this, "Modifiche salvate", Toast.LENGTH_SHORT).show()
    }
    
    private fun handleAddUnit() {
        val article = currentArticle ?: return
        
        val description = unitDescriptionEditText.text.toString()
        val quantity = unitQuantityEditText.text.toString().toIntOrNull()
        val height = unitHeightEditText.text.toString().toFloatOrNull()
        val width = unitWidthEditText.text.toString().toFloatOrNull()
        val length = unitLengthEditText.text.toString().toFloatOrNull()
        val weight = unitWeightEditText.text.toString().toFloatOrNull()

        if (description.isBlank() || quantity == null || height == null || width == null || length == null) {
            Toast.makeText(this, "Descrizione, quantità e dimensioni sono obbligatori", Toast.LENGTH_LONG).show()
            return
        }
        
        val newUnit = UnitaDiCarico(
            articoloId = article.id,
            descrizioneUnita = description,
            quantitaPezzi = quantity,
            altezza = height,
            larghezza = width,
            lunghezza = length,
            pesoTotale = weight
        )
        
        viewModel.addLoadingUnit(newUnit)
        
        clearUnitFields()
        hideKeyboardAndClearFocus(addUnitButton)
        Toast.makeText(this, "Unità di carico aggiunta", Toast.LENGTH_SHORT).show()
    }
    
    private fun clearUnitFields() {
        unitDescriptionEditText.setText("")
        unitQuantityEditText.setText("")
        unitHeightEditText.setText("")
        unitWidthEditText.setText("")
        unitLengthEditText.setText("")
        unitWeightEditText.setText("")
    }
    
    private fun hideKeyboardAndClearFocus(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
        currentFocus?.clearFocus()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}