package com.dramaflow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.dramaflow.app.data.AppDatabase
import com.dramaflow.app.data.CatalogItem
import com.dramaflow.app.data.CatalogRepository
import com.dramaflow.app.ui.AppRoot
import com.dramaflow.app.ui.DramaFlowTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DramaFlowTheme {
                val context = LocalContext.current
                val dao = remember { AppDatabase.get(context).libraryDao() }
                val catalog by produceState(initialValue = emptyList<CatalogItem>()) {
                    value = CatalogRepository.load(context)
                }
                AppRoot(catalog, dao)
            }
        }
    }
}
