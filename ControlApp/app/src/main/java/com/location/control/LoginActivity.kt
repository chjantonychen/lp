package com.location.control

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.location.control.util.PreferencesManager

class LoginActivity : AppCompatActivity() {

    private val TAG = "LoginActivity"
    
    private lateinit var etUsername: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var etConfirmPassword: TextInputEditText
    private lateinit var tilConfirmPassword: TextInputLayout
    private lateinit var btnLogin: Button
    private lateinit var btnRegister: Button
    private lateinit var tvError: TextView
    
    private lateinit var prefsManager: PreferencesManager
    
    private var isRegisterMode = false
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        prefsManager = PreferencesManager.getInstance(this)
        
        // 检查是否已登录
        if (prefsManager.isLoggedIn()) {
            goToMain()
            return
        }
        
        setContentView(R.layout.activity_login)
        
        initViews()
        setupListeners()
    }
    
    private fun initViews() {
        etUsername = findViewById(R.id.etUsername)
        etPassword = findViewById(R.id.etPassword)
        etConfirmPassword = findViewById(R.id.etConfirmPassword)
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword)
        btnLogin = findViewById(R.id.btnLogin)
        btnRegister = findViewById(R.id.btnRegister)
        tvError = findViewById(R.id.tvError)
        
        // 恢复保存的用户名
        etUsername.setText(prefsManager.savedUsername)
    }
    
    private fun setupListeners() {
        btnLogin.setOnClickListener {
            if (isRegisterMode) {
                // 切换到登录模式
                switchToLoginMode()
            } else {
                // 执行登录
                login()
            }
        }
        
        btnRegister.setOnClickListener {
            if (isRegisterMode) {
                // 执行注册
                register()
            } else {
                // 切换到注册模式
                switchToRegisterMode()
            }
        }
    }
    
    private fun switchToRegisterMode() {
        isRegisterMode = true
        tilConfirmPassword.visibility = View.VISIBLE
        btnLogin.text = getString(R.string.login)
        btnRegister.text = getString(R.string.register)
        tvError.visibility = View.GONE
    }
    
    private fun switchToLoginMode() {
        isRegisterMode = false
        tilConfirmPassword.visibility = View.GONE
        btnLogin.text = getString(R.string.login)
        btnRegister.text = getString(R.string.register)
        tvError.visibility = View.GONE
    }
    
    private fun login() {
        val username = etUsername.text.toString().trim()
        val password = etPassword.text.toString()
        
        if (username.isEmpty()) {
            showError(getString(R.string.error_username_required))
            return
        }
        
        if (password.isEmpty()) {
            showError(getString(R.string.error_password_required))
            return
        }
        
        // 验证账号密码
        if (prefsManager.validateUser(username, password)) {
            prefsManager.saveLogin(username, password)
            Log.d(TAG, "Login successful: $username")
            goToMain()
        } else {
            showError(getString(R.string.error_invalid_credentials))
        }
    }
    
    private fun register() {
        val username = etUsername.text.toString().trim()
        val password = etPassword.text.toString()
        val confirmPassword = etConfirmPassword.text.toString()
        
        if (username.isEmpty()) {
            showError(getString(R.string.error_username_required))
            return
        }
        
        if (password.isEmpty()) {
            showError(getString(R.string.error_password_required))
            return
        }
        
        if (password.length < 6) {
            showError(getString(R.string.error_password_too_short))
            return
        }
        
        if (password != confirmPassword) {
            showError(getString(R.string.error_password_mismatch))
            return
        }
        
        // 注册用户
        if (prefsManager.registerUser(username, password)) {
            Toast.makeText(this, R.string.register_success, Toast.LENGTH_SHORT).show()
            prefsManager.saveLogin(username, password)
            goToMain()
        } else {
            showError(getString(R.string.error_user_exists))
        }
    }
    
    private fun showError(message: String) {
        tvError.text = message
        tvError.visibility = View.VISIBLE
    }
    
    private fun goToMain() {
        val intent = Intent(this, MainActivity::class.java)
        startActivity(intent)
        finish()
    }
}
