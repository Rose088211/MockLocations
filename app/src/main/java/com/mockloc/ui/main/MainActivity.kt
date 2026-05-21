package com.mockloc.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.commit
import androidx.lifecycle.lifecycleScope
import org.koin.androidx.viewmodel.ext.android.viewModel
import com.mockloc.R
import com.mockloc.ui.update.UpdateDialogFragment
import com.mockloc.util.UpdateChecker
import kotlinx.coroutines.launch
import timber.log.Timber


class MainActivity : AppCompatActivity() {

    private val simulationViewModel: SimulationViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (savedInstanceState == null) {
            supportFragmentManager.commit {
                setReorderingAllowed(true)
                add(R.id.root_layout, MainFragment(), "main_fragment")
            }
        }

        // ✅ 优化：延迟检查更新，避免阻塞 Activity 启动
        lifecycleScope.launch {
            // 等待 1 秒后再检查更新，让 UI 先渲染完成
            kotlinx.coroutines.delay(1000)
            checkForUpdate()
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val isNight = (newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        Timber.d("MainActivity configuration changed: isNight=$isNight")
        
        // ✅ 通知 MainFragment 主题已变更
        supportFragmentManager.findFragmentByTag("main_fragment")?.let { fragment ->
            if (fragment is com.mockloc.ui.main.MainFragment) {
                fragment.onConfigurationChanged(newConfig)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        simulationViewModel.bindService()
        Timber.d("MainActivity: triggered service bind via ServiceConnector")
    }

    override fun onStop() {
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        simulationViewModel.unbindService()
        Timber.d("MainActivity: triggered service unbind via ServiceConnector")
    }

    private fun checkForUpdate() {
        lifecycleScope.launch {
            try {
                val updateChecker = UpdateChecker(this@MainActivity)
                val result = updateChecker.checkForUpdate()

                result.onSuccess { updateInfo ->
                    if (updateInfo != null) {
                        Timber.d("发现新版本: ${updateInfo.versionName}")
                        UpdateDialogFragment.newInstance(updateInfo)
                            .show(supportFragmentManager, "update_dialog")
                    } else {
                        Timber.d("当前已是最新版本")
                    }
                }.onFailure { error ->
                    Timber.w(error, "检查更新失败")
                }
            } catch (e: Exception) {
                Timber.e(e, "检查更新异常")
            }
        }
    }
}
