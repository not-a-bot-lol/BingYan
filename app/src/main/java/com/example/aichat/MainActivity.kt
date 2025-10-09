package com.example.aichat

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.aichat.adapter.ChatAdapter
import com.example.aichat.adapter.ConversationAdapter
import com.example.aichat.viewmodel.ChatViewModel

class MainActivity : AppCompatActivity() {

    private lateinit var viewModel: ChatViewModel

    // 主聊天界面组件
    private lateinit var recyclerView: RecyclerView
    private lateinit var etMessage: EditText
    private lateinit var btnSend: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var tvError: TextView
    private lateinit var btnRetry: Button
    private lateinit var errorLayout: LinearLayout
    private lateinit var adapter: ChatAdapter

    // 对话列表相关组件
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var conversationRecyclerView: RecyclerView
    private lateinit var conversationAdapter: ConversationAdapter
    private lateinit var btnMenu: ImageButton
    private lateinit var btnNewChat: ImageButton
    private lateinit var btnNewChatInDrawer: Button
    private lateinit var btnCloseDrawer: ImageButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupViewModel()
        setupRecyclerView()
        setupConversationRecyclerView()
        setupObservers()
        setupClickListeners()
        setupBackPressedHandler() // 新增：设置返回按钮处理
    }

    private fun initViews() {
        // 主聊天界面组件
        recyclerView = findViewById(R.id.recyclerView)
        etMessage = findViewById(R.id.etMessage)
        btnSend = findViewById(R.id.btnSend)
        progressBar = findViewById(R.id.progressBar)
        tvError = findViewById(R.id.tvError)
        btnRetry = findViewById(R.id.btnRetry)
        errorLayout = findViewById(R.id.errorLayout)

        // 对话列表组件
        drawerLayout = findViewById(R.id.drawerLayout)
        conversationRecyclerView = findViewById(R.id.conversationRecyclerView)
        btnMenu = findViewById(R.id.btnMenu)
        btnNewChat = findViewById(R.id.btnNewChat)
        btnNewChatInDrawer = findViewById(R.id.btnNewChatInDrawer)
        btnCloseDrawer = findViewById(R.id.btnCloseDrawer)

        // 设置工具栏
        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
    }

    private fun setupViewModel() {
        viewModel = ViewModelProvider(this).get(ChatViewModel::class.java)
    }

    private fun setupRecyclerView() {
        adapter = ChatAdapter()
        recyclerView.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        recyclerView.adapter = adapter
    }

    private fun setupConversationRecyclerView() {
        conversationAdapter = ConversationAdapter(
            onConversationClick = { conversationId ->
                viewModel.switchConversation(conversationId)
                drawerLayout.closeDrawers()
            },
            onConversationDelete = { conversationId ->
                showDeleteConfirmationDialog(conversationId)
            }
        )

        conversationRecyclerView.layoutManager = LinearLayoutManager(this)
        conversationRecyclerView.adapter = conversationAdapter
    }

    private fun setupObservers() {
        // 观察当前对话消息
        viewModel.messages.observe(this) { messages ->
            adapter.submitList(messages.toList())
            if (messages.isNotEmpty()) {
                recyclerView.postDelayed({
                    recyclerView.smoothScrollToPosition(messages.size - 1)
                }, 100)
            }
        }

        // 观察对话列表
        viewModel.conversations.observe(this) { conversations ->
            conversationAdapter.submitList(conversations)
        }

        // 观察加载状态
        viewModel.isLoading.observe(this) { isLoading ->
            progressBar.isVisible = isLoading
            btnSend.isEnabled = !isLoading
            etMessage.isEnabled = !isLoading

            // 在加载时禁用抽屉操作
            btnMenu.isEnabled = !isLoading
            btnNewChat.isEnabled = !isLoading
        }

        // 观察错误信息
        viewModel.errorMessage.observe(this) { error ->
            if (error.isNullOrEmpty()) {
                errorLayout.visibility = View.GONE
            } else {
                errorLayout.visibility = View.VISIBLE
                tvError.text = error
            }
        }

        // 观察当前对话ID变化
        viewModel.currentConversationId.observe(this) { conversationId ->
            // 更新工具栏标题显示当前对话
            updateToolbarTitle(conversationId)
        }
    }

    private fun setupClickListeners() {
        // 发送消息
        btnSend.setOnClickListener {
            sendMessage()
        }

        // 重试按钮
        btnRetry.setOnClickListener {
            viewModel.retryLastMessage()
        }

        // 打开对话列表抽屉
        btnMenu.setOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }

        // 工具栏新建对话按钮
        btnNewChat.setOnClickListener {
            viewModel.createNewConversation()
        }

        // 抽屉内新建对话按钮
        btnNewChatInDrawer.setOnClickListener {
            viewModel.createNewConversation()
            drawerLayout.closeDrawers()
        }

        // 关闭抽屉按钮
        btnCloseDrawer.setOnClickListener {
            drawerLayout.closeDrawers()
        }

        // 输入框回车键发送
        etMessage.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else {
                false
            }
        }

        // 点击错误信息区域清除错误
        errorLayout.setOnClickListener {
            viewModel.clearError()
        }
    }

    // 新增：设置返回按钮处理
    private fun setupBackPressedHandler() {
        val onBackPressedCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    // 如果抽屉没有打开，执行默认的返回行为
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, onBackPressedCallback)
    }

    private fun sendMessage() {
        val message = etMessage.text.toString().trim()
        if (message.isNotEmpty()) {
            viewModel.sendMessage(message)
            etMessage.text.clear()

            // 隐藏键盘
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(etMessage.windowToken, 0)
        } else {
            Toast.makeText(this, "请输入消息", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateToolbarTitle(conversationId: Long?) {
        val conversations = viewModel.conversations.value
        val currentConversation = conversations?.find { it.id == conversationId }

        // 更新工具栏标题
        supportActionBar?.title = currentConversation?.title ?: "AI聊天助手"
    }

    private fun showDeleteConfirmationDialog(conversationId: Long) {
        val conversations = viewModel.conversations.value
        val conversation = conversations?.find { it.id == conversationId }

        AlertDialog.Builder(this)
            .setTitle("删除对话")
            .setMessage("确定要删除对话\"${conversation?.title}\"吗？此操作不可恢复。")
            .setPositiveButton("删除") { dialog, _ ->
                viewModel.deleteConversation(conversationId)
                dialog.dismiss()
            }
            .setNegativeButton("取消") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    // 删除原有的 onBackPressed 方法
    // override fun onBackPressed() {
    //     if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
    //         drawerLayout.closeDrawer(GravityCompat.START)
    //     } else {
    //         super.onBackPressed()
    //     }
    // }
}