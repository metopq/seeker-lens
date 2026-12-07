package com.seekerlens.app.usecase

import android.net.Uri
import com.solana.publickey.SolanaPublicKey
import com.solana.transaction.AccountMeta
import com.solana.transaction.Message
import com.solana.transaction.Transaction
import com.solana.transaction.TransactionInstruction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MemoTransactionUseCase {
    private const val MEMO_PROGRAM_ID = "MemoSq4gqABAXKb96qnH8TysNcWxMyWCqXgDLGmfcHr"

    suspend operator fun invoke(rpcUri: Uri, address: SolanaPublicKey, message: String): Transaction =
        withContext(Dispatchers.IO) {
            val memoProgramId = SolanaPublicKey.from(MEMO_PROGRAM_ID)
            val memoInstruction = TransactionInstruction(
                memoProgramId,
                listOf(AccountMeta(address, true, true)),
                message.encodeToByteArray()
            )

            val blockhash = RecentBlockhashUseCase(rpcUri)
            val memoTxMessage = Message.Builder()
                .addInstruction(memoInstruction)
                .setRecentBlockhash(blockhash)
                .build()
            return@withContext Transaction(memoTxMessage)
        }
}
