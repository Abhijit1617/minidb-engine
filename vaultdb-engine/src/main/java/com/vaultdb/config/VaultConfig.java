package com.vaultdb.config;

import java.nio.file.Path;

public final class VaultConfig {
    public static final int DEFAULT_PAGE_SIZE = 4096;
    public static final int DEFAULT_BUFFER_POOL_PAGES = 64;
    public static final int DEFAULT_BTREE_ORDER = 32;

    private final Path dataDirectory;
    private final int pageSize;
    private final int bufferPoolSize;
    private final int bTreeOrder;
    private final boolean walEnabled;

    private VaultConfig(Builder builder) {
        this.dataDirectory = builder.dataDirectory;
        this.pageSize = builder.pageSize;
        this.bufferPoolSize = builder.bufferPoolSize;
        this.bTreeOrder = builder.bTreeOrder;
        this.walEnabled = builder.walEnabled;
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public int getPageSize() {
        return pageSize;
    }

    public int getBufferPoolSize() {
        return bufferPoolSize;
    }

    public int getBTreeOrder() {
        return bTreeOrder;
    }

    public boolean isWalEnabled() {
        return walEnabled;
    }

    public static Builder builder(Path dataDirectory) {
        return new Builder(dataDirectory);
    }

    public static final class Builder {
        private final Path dataDirectory;
        private int pageSize = DEFAULT_PAGE_SIZE;
        private int bufferPoolSize = DEFAULT_BUFFER_POOL_PAGES;
        private int bTreeOrder = DEFAULT_BTREE_ORDER;
        private boolean walEnabled = true;

        private Builder(Path dataDirectory) {
            if (dataDirectory == null) {
                throw new IllegalArgumentException("dataDirectory cannot be null");
            }
            this.dataDirectory = dataDirectory;
        }

        public Builder pageSize(int pageSize) {
            if (pageSize < 512) {
                throw new IllegalArgumentException("pageSize must be at least 512 bytes");
            }
            this.pageSize = pageSize;
            return this;
        }

        public Builder bufferPoolSize(int bufferPoolSize) {
            if (bufferPoolSize < 2) {
                throw new IllegalArgumentException("bufferPoolSize must be at least 2 pages");
            }
            this.bufferPoolSize = bufferPoolSize;
            return this;
        }

        public Builder bTreeOrder(int bTreeOrder) {
            if (bTreeOrder < 4) {
                throw new IllegalArgumentException("bTreeOrder must be at least 4");
            }
            this.bTreeOrder = bTreeOrder;
            return this;
        }

        public Builder walEnabled(boolean walEnabled) {
            this.walEnabled = walEnabled;
            return this;
        }

        public VaultConfig build() {
            return new VaultConfig(this);
        }
    }
}
