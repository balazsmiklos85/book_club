# frozen_string_literal: true

source 'https://rubygems.org'

gem 'hanami', '~> 3.1.0'
gem 'hanami-action', '~> 3.1.0'
gem 'hanami-assets', '~> 3.1.0'
gem 'hanami-db', '~> 3.1.0'
gem 'hanami-mailer', '~> 3.1.0'
gem 'hanami-router', '~> 3.1.0'
gem 'hanami-view', '~> 3.1.0'

gem 'dry-operation', '>= 1.2.0'
gem 'dry-types', '~> 1.7'
gem 'dry-validation', '~> 1.12'
gem 'i18n', '~> 1.14'
gem 'puma', '>= 7.1'
gem 'rake'
gem 'sqlite3'

group :development do
  gem 'hanami-webconsole', '~> 3.1.0'
end

group :development, :test do
  gem 'dotenv'
  # Syntax highlighting SQL logs
  gem 'rouge'
end

group :cli, :development do
  gem 'hanami-reloader', '~> 3.1.0'
end

group :cli, :development, :test do
  gem 'hanami-rspec', '~> 3.1.0'
  gem 'rubocop'
  gem 'rubocop-capybara'
  gem 'rubocop-i18n'
  gem 'rubocop-rake'
end

group :test do
  gem 'capybara'
  gem 'database_cleaner-sequel'
  gem 'mutineer'
  gem 'rack-test'
end
